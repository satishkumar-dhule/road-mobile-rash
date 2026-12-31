using System;
using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Rendering
{
    public sealed class WeatherController : MonoBehaviour
    {
        // SignalTrap/WindshieldRain
        private static readonly int RainIntensityId = Shader.PropertyToID("_RainIntensity");
        private static readonly int WiperPhaseId = Shader.PropertyToID("_WiperPhase");
        private static readonly int WiperActiveId = Shader.PropertyToID("_WiperActive");
        private static readonly int VelocityShearId = Shader.PropertyToID("_VelocityShear");
        private static readonly int GlareStrengthId = Shader.PropertyToID("_GlareStrength");

        // Global shader uniforms
        private static readonly int WetnessId = Shader.PropertyToID("_Wetness");
        private static readonly int GlobalWindShearId = Shader.PropertyToID("_GlobalWindShear");

        // SignalTrap/RoadAsphaltWet
        private static readonly int PuddleThresholdId = Shader.PropertyToID("_PuddleThreshold");
        private static readonly int RippleSpeedId = Shader.PropertyToID("_RippleSpeed");
        private static readonly int ReflectionIntensityId = Shader.PropertyToID("_ReflectionIntensity");

        // SignalTrap/VolumetricLightCone
        private static readonly int ConeIntensityId = Shader.PropertyToID("_Intensity");

        [SerializeField] private Material windshieldRainMaterial;
        [SerializeField] private Material[] roadMaterials;
        [SerializeField] private Renderer[] volumetricCones;
        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private float tunnelBlendSpeed = 2.5f;
        [SerializeField] private float tunnelFogDensity = 0.018f;
        [SerializeField] private float tunnelExposureMultiplier = 0.72f;
        [SerializeField] private float maxSpeedForShearMph = 180f;
        [SerializeField] private bool updateRenderSettingsFog = true;

        private MaterialPropertyBlock _coneMpb;
        private GraphicsTierManager _boundTierManager;
        private RashWeather _activeWeather = RashWeather.Clear;
        private float _wetness;
        private float _puddleStrength;
        private float _rainIntensity;
        private float _playerSpeedMph;
        private float _tunnelFactor;
        private float _wiperCycle;
        private float _wiperPhase;
        private bool _wiperRunning;
        private bool _isNight;
        private bool _inTunnel;
        private float _baseFogDensity = 0.004f;
        private Color _baseFogColor = new Color(0.55f, 0.62f, 0.72f, 1f);
        private bool _dirty = true;

        public float TunnelFactor => _tunnelFactor;
        public float ExposureFactor => Mathf.Lerp(1f, tunnelExposureMultiplier, _tunnelFactor);
        public RashWeather ActiveWeather => _activeWeather;
        public bool IsNight => _isNight;
        public float CurrentWetness => _wetness;
        public float CurrentPuddleStrength => _puddleStrength;

        private void Awake()
        {
            _coneMpb = new MaterialPropertyBlock();
            _baseFogDensity = RenderSettings.fogDensity;
            _baseFogColor = RenderSettings.fogColor;
        }

        private void OnEnable()
        {
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);
            _dirty = true;
            ApplyShaderState(_rainIntensity * (1f - _tunnelFactor));
            _dirty = false;
        }

        private void OnDisable()
        {
            UnbindTierManager();
            Shader.SetGlobalFloat(WetnessId, 0f);
            Shader.SetGlobalVector(GlobalWindShearId, Vector4.zero);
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
                _boundTierManager.TierChanged += OnTierChanged;
            }

            _dirty = true;
        }

        private void OnTierChanged(QualityTier tier)
        {
            _dirty = true;
        }

        private void UnbindTierManager()
        {
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged -= OnTierChanged;
                _boundTierManager = null;
            }
        }

        private void Update()
        {
            float dt = Time.deltaTime;
            float targetTunnel = _inTunnel ? 1f : 0f;
            float nextTunnel = Mathf.MoveTowards(_tunnelFactor, targetTunnel, dt * Mathf.Max(0.1f, tunnelBlendSpeed));
            bool tunnelChanged = Mathf.Abs(nextTunnel - _tunnelFactor) > 0.0001f;
            _tunnelFactor = nextTunnel;

            float effectiveRain = _rainIntensity * (1f - _tunnelFactor);
            bool wiperChanged = StepWipers(dt, effectiveRain);

            if (_dirty || tunnelChanged || wiperChanged)
            {
                ApplyShaderState(effectiveRain);
                _dirty = false;
            }
        }

        public void ApplyBiome(BiomeDefDto biome)
        {
            if (biome == null)
            {
                return;
            }

            RashWeather weather = ParseWeather(biome.weather);
            float wetness;
            float puddleStrength;

            if (biome.wetAsphalt)
            {
                wetness = weather == RashWeather.Rain ? 0.90f : 0.55f;
                puddleStrength = weather == RashWeather.Rain ? 0.85f : 0.45f;
            }
            else if (weather == RashWeather.Rain)
            {
                wetness = 0.75f;
                puddleStrength = 0.55f;
            }
            else
            {
                wetness = 0f;
                puddleStrength = 0f;
            }

            _baseFogColor = ArgbToColor(biome.fogTintHex);
            ApplyWeather(weather, wetness, puddleStrength, biome.isNight);
        }

        public void ApplyWeather(RashWeather weather, float wetness, float puddleStrength, bool isNight)
        {
            _activeWeather = weather;
            _wetness = Mathf.Clamp01(wetness);
            _puddleStrength = Mathf.Clamp01(puddleStrength);
            _isNight = isNight;

            switch (weather)
            {
                case RashWeather.Rain:
                    _rainIntensity = Mathf.Clamp01(Mathf.Max(0.45f, _wetness));
                    _baseFogDensity = isNight ? 0.011f : 0.0085f;
                    break;
                case RashWeather.Dust:
                    _rainIntensity = 0f;
                    _baseFogDensity = 0.012f;
                    break;
                case RashWeather.Snow:
                    _rainIntensity = 0f;
                    _baseFogDensity = 0.010f;
                    break;
                default:
                    _rainIntensity = 0f;
                    _baseFogDensity = isNight ? 0.0055f : 0.0032f;
                    break;
            }

            _dirty = true;
            ApplyShaderState(_rainIntensity * (1f - _tunnelFactor));
            _dirty = false;
        }

        public void SetPlayerSpeedMph(float speedMph)
        {
            float clamped = Mathf.Max(0f, speedMph);
            if (Mathf.Abs(clamped - _playerSpeedMph) > 0.01f)
            {
                _playerSpeedMph = clamped;
                _dirty = true;
            }
        }

        public void SetInTunnel(bool inTunnel)
        {
            if (_inTunnel != inTunnel)
            {
                _inTunnel = inTunnel;
                _dirty = true;
            }
        }

        public void SetWindshieldRainMaterial(Material mat)
        {
            windshieldRainMaterial = mat;
            _dirty = true;
        }

        public void SetRoadMaterials(Material[] mats)
        {
            roadMaterials = mats;
            _dirty = true;
        }

        public void SetVolumetricCones(Renderer[] cones)
        {
            volumetricCones = cones;
            _dirty = true;
        }

        private bool StepWipers(float dt, float effectiveRain)
        {
            bool shouldSweep = effectiveRain > 0.05f;
            if (shouldSweep)
            {
                _wiperRunning = true;
            }

            if (!_wiperRunning)
            {
                return false;
            }

            float prevPhase = _wiperPhase;
            float cyclesPerSecond = 0.65f + effectiveRain * 1.15f;
            _wiperCycle += dt * cyclesPerSecond;

            if (!shouldSweep && _wiperCycle >= 1f)
            {
                _wiperCycle = 0f;
                _wiperPhase = 0f;
                _wiperRunning = false;
                return Mathf.Abs(prevPhase - _wiperPhase) > 0.0001f;
            }

            if (_wiperCycle >= 1f)
            {
                _wiperCycle -= Mathf.Floor(_wiperCycle);
            }

            _wiperPhase = Mathf.PingPong(_wiperCycle * 2f, 1f);
            return Mathf.Abs(prevPhase - _wiperPhase) > 0.0001f;
        }

        private void ApplyShaderState(float effectiveRain)
        {
            float velocityShear = Mathf.Clamp01(_playerSpeedMph / Mathf.Max(1f, maxSpeedForShearMph));
            float glareStrength = Mathf.Clamp01(
                (_isNight ? 0.85f : 0.30f) * (0.35f + 0.65f * effectiveRain) + _tunnelFactor * 0.25f);

            if (windshieldRainMaterial != null)
            {
                windshieldRainMaterial.SetFloat(RainIntensityId, effectiveRain);
                windshieldRainMaterial.SetFloat(WiperPhaseId, _wiperPhase);
                windshieldRainMaterial.SetFloat(WiperActiveId, _wiperRunning ? 1f : 0f);
                windshieldRainMaterial.SetVector(VelocityShearId, new Vector4(0f, velocityShear, 0f, 0f));
                windshieldRainMaterial.SetFloat(GlareStrengthId, glareStrength);
            }

            float effectiveWetness = _wetness * (1f - _tunnelFactor * 0.85f);
            float effectivePuddles = _puddleStrength * (1f - _tunnelFactor * 0.90f);
            float puddleThreshold = Mathf.Lerp(0.98f, 0.30f, effectivePuddles);
            float rippleSpeed = effectiveRain > 0.01f ? Mathf.Lerp(0.6f, 2.2f, effectiveRain) : 0f;
            float reflectionIntensity = Mathf.Clamp01(effectiveWetness * (_isNight ? 1.0f : 0.72f));

            Shader.SetGlobalFloat(WetnessId, effectiveWetness);
            Shader.SetGlobalVector(GlobalWindShearId, ComputeGlobalWindShear(effectiveRain));

            if (roadMaterials != null)
            {
                for (int i = 0; i < roadMaterials.Length; i++)
                {
                    Material mat = roadMaterials[i];
                    if (mat == null)
                    {
                        continue;
                    }

                    mat.SetFloat(PuddleThresholdId, puddleThreshold);
                    mat.SetFloat(RippleSpeedId, rippleSpeed);
                    mat.SetFloat(ReflectionIntensityId, reflectionIntensity);
                }
            }

            ApplyVolumetricCones();

            if (updateRenderSettingsFog)
            {
                RenderSettings.fogColor = _baseFogColor;
                RenderSettings.fogDensity = Mathf.Lerp(_baseFogDensity, tunnelFogDensity, _tunnelFactor);
            }
        }

        private void ApplyVolumetricCones()
        {
            if (volumetricCones == null || volumetricCones.Length == 0)
            {
                return;
            }

            if (_coneMpb == null)
            {
                _coneMpb = new MaterialPropertyBlock();
            }

            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            bool tierAllowsCones = manager == null || manager.ActiveDef == null || manager.ActiveDef.enableVolumetricCones;

            float baseIntensity = _isNight
                ? 1.0f
                : (_activeWeather == RashWeather.Clear ? 0.20f : 0.55f);
            float intensity = tierAllowsCones ? Mathf.Lerp(baseIntensity, 1.0f, _tunnelFactor) : 0f;
            bool renderCones = tierAllowsCones && intensity > 0.01f;

            for (int i = 0; i < volumetricCones.Length; i++)
            {
                Renderer cone = volumetricCones[i];
                if (cone == null)
                {
                    continue;
                }

                cone.enabled = renderCones;
                if (!renderCones)
                {
                    continue;
                }

                cone.GetPropertyBlock(_coneMpb);
                _coneMpb.SetFloat(ConeIntensityId, intensity);
                cone.SetPropertyBlock(_coneMpb);
            }
        }

        private Vector4 ComputeGlobalWindShear(float effectiveRain)
        {
            float outsideFactor = 1f - _tunnelFactor;
            switch (_activeWeather)
            {
                case RashWeather.Rain:
                    return new Vector4(0.12f * effectiveRain, 0.08f * effectiveRain, 0f, 0f);
                case RashWeather.Dust:
                case RashWeather.Snow:
                    return new Vector4(0.10f * outsideFactor, 0.05f * outsideFactor, 0f, 0f);
                default:
                    return Vector4.zero;
            }
        }

        private static RashWeather ParseWeather(string weather)
        {
            if (string.Equals(weather, "Rain", StringComparison.OrdinalIgnoreCase))
            {
                return RashWeather.Rain;
            }

            if (string.Equals(weather, "Dust", StringComparison.OrdinalIgnoreCase))
            {
                return RashWeather.Dust;
            }

            if (string.Equals(weather, "Snow", StringComparison.OrdinalIgnoreCase))
            {
                return RashWeather.Snow;
            }

            return RashWeather.Clear;
        }

        private static Color ArgbToColor(uint argb)
        {
            RgbaColor c = RgbaColor.FromHex(argb);
            return new Color32(c.R, c.G, c.B, c.A);
        }
    }
}
