using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class PoliceStrobeDriver : MonoBehaviour
    {
        // SignalTrap/PoliceStrobeEmissive
        private static readonly int HdrIntensityId = Shader.PropertyToID("_HdrIntensity");
        private static readonly int PulseRateId = Shader.PropertyToID("_PulseRate");
        private static readonly int PhaseOffsetId = Shader.PropertyToID("_PhaseOffset");
        private static readonly int IdleFloorId = Shader.PropertyToID("_IdleFloor");

        [SerializeField] private Renderer[] strobeRenderers;
        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private float activeHdrIntensity = 4.0f;
        [SerializeField] private float activePulseRate = 6.0f;
        [SerializeField] private float calmHdrIntensity = 0.65f;
        [SerializeField] private float phaseOffset;
        [SerializeField] private float idleFloor = 0.08f;
        [SerializeField] private bool strobeActive = true;

        private MaterialPropertyBlock _mpb;
        private GraphicsTierManager _boundTierManager;
        private bool _calmModeOverride;
        private bool _hasCalmModeOverride;

        public bool IsCalmModeEffective =>
            _hasCalmModeOverride
                ? _calmModeOverride
                : (_boundTierManager != null && _boundTierManager.CalmModeEnabled);

        private void Awake()
        {
            _mpb = new MaterialPropertyBlock();
        }

        private void OnEnable()
        {
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);
            ApplyNow();
        }

        private void OnDisable()
        {
            UnbindTierManager();
        }

        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager)
            {
                return;
            }

            UnbindTierManager();
            _boundTierManager = manager;
            if (_boundTierManager != null)
            {
                _boundTierManager.CalmModeChanged += OnCalmModeChanged;
            }

            ApplyNow();
        }

        public void SetTargetRenderers(Renderer[] renderers)
        {
            strobeRenderers = renderers;
            ApplyNow();
        }

        public void SetStrobeActive(bool active)
        {
            if (strobeActive == active)
            {
                return;
            }

            strobeActive = active;
            ApplyNow();
        }

        public void SetPulseParams(float hdrIntensity, float pulseRate, float phaseOffsetValue, float idleFloorValue)
        {
            activeHdrIntensity = Mathf.Max(0f, hdrIntensity);
            activePulseRate = Mathf.Max(0f, pulseRate);
            phaseOffset = phaseOffsetValue;
            idleFloor = Mathf.Max(0f, idleFloorValue);
            ApplyNow();
        }

        public void SetCalmModeOverride(bool calmMode)
        {
            _hasCalmModeOverride = true;
            _calmModeOverride = calmMode;
            ApplyNow();
        }

        public void ClearCalmModeOverride()
        {
            _hasCalmModeOverride = false;
            ApplyNow();
        }

        public void ApplyNow()
        {
            if (strobeRenderers == null || strobeRenderers.Length == 0)
            {
                return;
            }

            if (_mpb == null)
            {
                _mpb = new MaterialPropertyBlock();
            }

            bool calmMode = IsCalmModeEffective;
            float intensity;
            float pulseRate;

            if (!strobeActive)
            {
                intensity = idleFloor;
                pulseRate = 0f;
            }
            else if (calmMode)
            {
                // Strictly clamp strobe pulsing off and keep a steady low emissive floor in calm mode.
                intensity = Mathf.Min(Mathf.Max(idleFloor, calmHdrIntensity), activeHdrIntensity);
                pulseRate = 0f;
            }
            else
            {
                intensity = activeHdrIntensity;
                pulseRate = activePulseRate;
            }

            _mpb.Clear();
            _mpb.SetFloat(HdrIntensityId, intensity);
            _mpb.SetFloat(PulseRateId, pulseRate);
            _mpb.SetFloat(PhaseOffsetId, phaseOffset);
            _mpb.SetFloat(IdleFloorId, idleFloor);

            for (int i = 0; i < strobeRenderers.Length; i++)
            {
                Renderer r = strobeRenderers[i];
                if (r != null)
                {
                    r.SetPropertyBlock(_mpb);
                }
            }
        }

        private void OnCalmModeChanged(bool calmModeEnabled)
        {
            ApplyNow();
        }

        private void UnbindTierManager()
        {
            if (_boundTierManager != null)
            {
                _boundTierManager.CalmModeChanged -= OnCalmModeChanged;
                _boundTierManager = null;
            }
        }
    }
}
