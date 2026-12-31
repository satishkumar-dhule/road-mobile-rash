using System;
using SignalTrap.Core;
using UnityEngine;
#if ADAPTIVE_PERFORMANCE_ENABLED
using UnityEngine.AdaptivePerformance;
#endif
#if URP_ENABLED
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;
#endif

namespace SignalTrap.Rendering
{
    public sealed class GraphicsTierManager : MonoBehaviour
    {
        private static readonly int CalmModeId = Shader.PropertyToID("_CalmMode");

        private const float ThermalWarningScale = 0.95f;
        private const float ThermalThrottlingScale = 0.90f;
        private const float MinScaleEpsilon = 0.001f;

        [SerializeField] private QualityTierDef[] qualityTiers;
        [SerializeField] private QualityTier initialTier = QualityTier.Balanced;
        [SerializeField] private bool calmModeEnabled;

        private readonly QualityTierDef[] _tierLookup = new QualityTierDef[3];
        private readonly QualityTierDef[] _runtimeCreated = new QualityTierDef[3];
        private readonly FrameTiming[] _frameTimings = new FrameTiming[1];

        private float _thermalScaleFactor = 1.0f;
        private bool _initialized;

#if ADAPTIVE_PERFORMANCE_ENABLED
        private IThermalStatus _subscribedThermalStatus;
#endif

        public static GraphicsTierManager Instance { get; private set; }

        public QualityTier ActiveTier { get; private set; } = QualityTier.Balanced;
        public QualityTierDef ActiveDef { get; private set; }
        public float CurrentRenderScale { get; private set; } = 0.85f;
        public bool CalmModeEnabled => calmModeEnabled;
        public float LastFrameTimeMs { get; private set; }

        public event Action<QualityTier> TierChanged;
        public event Action<bool> CalmModeChanged;

        private void Awake()
        {
            if (Instance == null)
            {
                Instance = this;
            }

            EnsureInitialized();
            ApplyTier(initialTier);
            ApplyCalmModeShaderGlobal();
        }

        private void OnEnable()
        {
            if (Instance == null)
            {
                Instance = this;
            }

            ApplyCalmModeShaderGlobal();
#if ADAPTIVE_PERFORMANCE_ENABLED
            SubscribeThermalEvents();
#endif
        }

        private void OnDisable()
        {
#if ADAPTIVE_PERFORMANCE_ENABLED
            UnsubscribeThermalEvents();
#endif
        }

        private void OnDestroy()
        {
#if ADAPTIVE_PERFORMANCE_ENABLED
            UnsubscribeThermalEvents();
#endif
            for (int i = 0; i < _runtimeCreated.Length; i++)
            {
                if (_runtimeCreated[i] != null)
                {
                    if (Application.isPlaying)
                    {
                        Destroy(_runtimeCreated[i]);
                    }
                    else
                    {
                        DestroyImmediate(_runtimeCreated[i]);
                    }

                    _runtimeCreated[i] = null;
                }
            }

            if (Instance == this)
            {
                Instance = null;
            }
        }

        private void Update()
        {
            SampleFrameTiming();
        }

        public void RegisterQualityTiers(QualityTierDef[] defs)
        {
            for (int i = 0; i < _tierLookup.Length; i++)
            {
                _tierLookup[i] = null;
            }

            if (defs != null)
            {
                for (int i = 0; i < defs.Length; i++)
                {
                    QualityTierDef def = defs[i];
                    if (def == null)
                    {
                        continue;
                    }

                    int idx = ToIndex(def.tier);
                    _tierLookup[idx] = def;
                }
            }

            EnsureFallbackTiers();
            _initialized = true;
            ApplyTier(ActiveTier);
        }

        public void ApplyTier(QualityTier tier)
        {
            EnsureInitialized();

            QualityTierDef def = _tierLookup[ToIndex(tier)];
            if (def == null)
            {
                def = _tierLookup[ToIndex(QualityTier.Balanced)];
            }

            ActiveTier = def.tier;
            ActiveDef = def;

            QualitySettings.vSyncCount = 0;
            Application.targetFrameRate = Mathf.Max(30, def.targetFps);

            CurrentRenderScale = ComputeRenderScale(def, _thermalScaleFactor);
            ApplyPipelineSettings(def, CurrentRenderScale);

            TierChanged?.Invoke(ActiveTier);
        }

        public void CycleTier()
        {
            QualityTier next;
            switch (ActiveTier)
            {
                case QualityTier.Low:
                    next = QualityTier.Balanced;
                    break;
                case QualityTier.Balanced:
                    next = QualityTier.UltraLive;
                    break;
                default:
                    next = QualityTier.Low;
                    break;
            }

            ApplyTier(next);
        }

        public void SetCalmMode(bool enabled)
        {
            if (calmModeEnabled == enabled)
            {
                return;
            }

            calmModeEnabled = enabled;
            ApplyCalmModeShaderGlobal();
            CalmModeChanged?.Invoke(calmModeEnabled);
        }

        private void ApplyCalmModeShaderGlobal()
        {
            Shader.SetGlobalFloat(CalmModeId, calmModeEnabled ? 1f : 0f);
        }

        private void EnsureInitialized()
        {
            if (_initialized)
            {
                return;
            }

            if (qualityTiers != null && qualityTiers.Length > 0)
            {
                for (int i = 0; i < qualityTiers.Length; i++)
                {
                    QualityTierDef def = qualityTiers[i];
                    if (def != null)
                    {
                        _tierLookup[ToIndex(def.tier)] = def;
                    }
                }
            }

            EnsureFallbackTiers();
            _initialized = true;
        }

        private void EnsureFallbackTiers()
        {
            for (int i = 0; i < _tierLookup.Length; i++)
            {
                if (_tierLookup[i] != null)
                {
                    continue;
                }

                if (_runtimeCreated[i] == null)
                {
                    QualityTierDef created = ScriptableObject.CreateInstance<QualityTierDef>();
                    QualityTierDef.PopulateDefaults(created, (QualityTier)i);
                    created.hideFlags = HideFlags.HideAndDontSave;
                    _runtimeCreated[i] = created;
                }

                _tierLookup[i] = _runtimeCreated[i];
            }
        }

        private static int ToIndex(QualityTier tier)
        {
            int idx = (int)tier;
            if (idx < 0 || idx > 2)
            {
                return (int)QualityTier.Balanced;
            }

            return idx;
        }

        private static float ComputeRenderScale(QualityTierDef def, float thermalScale)
        {
            float minScale = Mathf.Clamp(def.minRenderScale, 0.5f, 1.0f);
            float maxScale = Mathf.Clamp(Mathf.Max(minScale, def.maxRenderScale), 0.5f, 1.0f);
            return Mathf.Clamp(maxScale * thermalScale, minScale, maxScale);
        }

        private void SampleFrameTiming()
        {
            FrameTimingManager.CaptureFrameTimings();
            uint count = FrameTimingManager.GetLatestTimings(1u, _frameTimings);
            if (count > 0u)
            {
                double cpuMs = _frameTimings[0].cpuFrameTime;
                double gpuMs = _frameTimings[0].gpuFrameTime;
                if (cpuMs > 0.0)
                {
                    LastFrameTimeMs = (float)cpuMs;
                    return;
                }

                if (gpuMs > 0.0)
                {
                    LastFrameTimeMs = (float)gpuMs;
                    return;
                }
            }

            LastFrameTimeMs = Time.unscaledDeltaTime * 1000f;
        }

        private void ApplyPipelineSettings(QualityTierDef def, float renderScale)
        {
#if URP_ENABLED
            UniversalRenderPipelineAsset urpAsset = GetActiveUrpAsset();
            if (urpAsset != null)
            {
                urpAsset.renderScale = renderScale;
                urpAsset.shadowCascadeCount = Mathf.Clamp(def.shadowCascades, 1, 4);
                urpAsset.shadowDistance = Mathf.Max(0f, def.shadowDistance);
            }
#endif
        }

        private void ApplyThermalScaleOnly()
        {
            if (ActiveDef == null)
            {
                return;
            }

            float nextScale = ComputeRenderScale(ActiveDef, _thermalScaleFactor);
            if (Mathf.Abs(nextScale - CurrentRenderScale) <= MinScaleEpsilon)
            {
                return;
            }

            CurrentRenderScale = nextScale;
#if URP_ENABLED
            UniversalRenderPipelineAsset urpAsset = GetActiveUrpAsset();
            if (urpAsset != null)
            {
                urpAsset.renderScale = CurrentRenderScale;
            }
#endif
        }

#if URP_ENABLED
        private static UniversalRenderPipelineAsset GetActiveUrpAsset()
        {
            RenderPipelineAsset asset = QualitySettings.renderPipeline;
            if (asset == null)
            {
#if UNITY_6000_0_OR_NEWER
                asset = GraphicsSettings.defaultRenderPipeline;
#else
                asset = GraphicsSettings.renderPipelineAsset;
#endif
            }

            return asset as UniversalRenderPipelineAsset;
        }
#endif

#if ADAPTIVE_PERFORMANCE_ENABLED
        private void SubscribeThermalEvents()
        {
            IAdaptivePerformance ap = Holder.Instance;
            if (ap == null || !ap.Active || ap.ThermalStatus == null)
            {
                return;
            }

            if (_subscribedThermalStatus != ap.ThermalStatus)
            {
                UnsubscribeThermalEvents();
                _subscribedThermalStatus = ap.ThermalStatus;
                _subscribedThermalStatus.ThermalEvent += OnThermalEvent;
            }

            OnThermalEvent(_subscribedThermalStatus.ThermalMetrics);
        }

        private void UnsubscribeThermalEvents()
        {
            if (_subscribedThermalStatus != null)
            {
                _subscribedThermalStatus.ThermalEvent -= OnThermalEvent;
                _subscribedThermalStatus = null;
            }
        }

        private void OnThermalEvent(ThermalMetrics metrics)
        {
            switch (metrics.WarningLevel)
            {
                case WarningLevel.Throttling:
                    _thermalScaleFactor = ThermalThrottlingScale;
                    break;
                case WarningLevel.ThrottlingImminent:
                    _thermalScaleFactor = ThermalWarningScale;
                    break;
                default:
                    _thermalScaleFactor = 1.0f;
                    break;
            }

            ApplyThermalScaleOnly();
        }
#endif
    }
}
