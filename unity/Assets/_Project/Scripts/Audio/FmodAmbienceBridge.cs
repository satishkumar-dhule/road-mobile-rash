using SignalTrap.Core;
using UnityEngine;
#if FMOD_ENABLED
using FMOD.Studio;
using FMODUnity;
#endif

namespace SignalTrap.Audio
{
    /// <summary>
    /// FMOD Studio ambience bridge for biome atmospheres, weather layers, road wetness,
    /// police sirens, and Doppler traffic pass-bys. Delegates cleanly to
    /// <see cref="ProceduralFallbackAudio"/> when <c>FMOD_ENABLED</c> is not defined.
    /// </summary>
    public sealed class FmodAmbienceBridge : MonoBehaviour
    {
#if FMOD_ENABLED
        [SerializeField] private string ambienceEventPath = "event:/Ambience/BiomeBed";
        [SerializeField] private string sirenEventPath = "event:/Ambience/PoliceSiren";
        [SerializeField] private string passByEventPath = "event:/Ambience/TrafficPassBy";

        private EventInstance _ambienceInstance;
        private EventInstance _sirenInstance;
        private bool _fmodInitialized;
#endif

        private ProceduralFallbackAudio _fallback;
        private string _biomeId = string.Empty;
        private RashWeather _weather = RashWeather.Clear;
        private float _lastSpeedMph;
        private float _lastWetness;
        private bool _lastIsCockpit;
        private bool _lastInTunnel;

        /// <summary>Gets the configured biome identifier.</summary>
        public string BiomeId => _biomeId;

        /// <summary>Gets the configured weather state.</summary>
        public RashWeather Weather => _weather;

        /// <summary>Gets the most recent speed passed to <see cref="UpdateEnvironment"/>.</summary>
        public float LastSpeedMph => _lastSpeedMph;

        /// <summary>Gets the most recent road wetness value in <c>[0, 1]</c>.</summary>
        public float LastWetness => _lastWetness;

        /// <summary>Gets whether the camera was last reported inside the cockpit.</summary>
        public bool LastIsCockpit => _lastIsCockpit;

        /// <summary>Gets whether the player was last reported inside a tunnel.</summary>
        public bool LastInTunnel => _lastInTunnel;

        private void Awake()
        {
            if (_fallback == null)
            {
                _fallback = GetComponent<ProceduralFallbackAudio>();
            }
#if FMOD_ENABLED
            EnsureFmodInstances();
#endif
        }

        private void OnDestroy()
        {
#if FMOD_ENABLED
            ReleaseInstance(ref _ambienceInstance);
            ReleaseInstance(ref _sirenInstance);
            _fmodInitialized = false;
#endif
        }

        /// <summary>
        /// Assigns the procedural fallback audio driver used when FMOD is unavailable.
        /// </summary>
        /// <param name="fallback">Procedural audio component.</param>
        public void SetFallback(ProceduralFallbackAudio fallback)
        {
            _fallback = fallback;
        }

        /// <summary>
        /// Configures biome ambience beds and weather parameterization.
        /// </summary>
        /// <param name="biomeId">Biome identifier string.</param>
        /// <param name="weather">Active weather condition.</param>
        public void ConfigureBiome(string biomeId, RashWeather weather)
        {
            _biomeId = biomeId ?? string.Empty;
            _weather = weather;

#if FMOD_ENABLED
            EnsureFmodInstances();
            if (_ambienceInstance.isValid())
            {
                if (!string.IsNullOrEmpty(_biomeId))
                {
                    _ambienceInstance.setParameterByNameWithLabel("Biome", _biomeId);
                }
                _ambienceInstance.setParameterByName("Weather", (float)_weather);
                EnsurePlaying(_ambienceInstance, true);
            }
#endif
        }

        /// <summary>
        /// Updates continuous environmental wind/tire/wetness parameters.
        /// When falling back to <see cref="ProceduralFallbackAudio"/>, state is cached without
        /// overwriting engine RPM parameters owned by <see cref="FmodVehicleAudio"/>.
        /// </summary>
        /// <param name="speedMph">Player ground speed in mph.</param>
        /// <param name="wetness">Normalized surface wetness in <c>[0, 1]</c>.</param>
        /// <param name="isCockpit"><c>true</c> when viewed from cockpit/dashcam.</param>
        /// <param name="inTunnel"><c>true</c> when inside a tunnel enclosure.</param>
        public void UpdateEnvironment(float speedMph, float wetness, bool isCockpit, bool inTunnel)
        {
            _lastSpeedMph = Mathf.Max(0f, speedMph);
            _lastWetness = Mathf.Clamp01(wetness);
            _lastIsCockpit = isCockpit;
            _lastInTunnel = inTunnel;

#if FMOD_ENABLED
            EnsureFmodInstances();
            if (_ambienceInstance.isValid())
            {
                _ambienceInstance.setParameterByName("SpeedMph", _lastSpeedMph);
                _ambienceInstance.setParameterByName("Wetness", _lastWetness);
                _ambienceInstance.setParameterByName("Cockpit", _lastIsCockpit ? 1f : 0f);
                _ambienceInstance.setParameterByName("InTunnel", _lastInTunnel ? 1f : 0f);
                EnsurePlaying(_ambienceInstance, true);
            }
#endif
        }

        /// <summary>
        /// Updates police pursuit siren proximity, heat level, and active playback state.
        /// </summary>
        /// <param name="active"><c>true</c> when pursuit sirens are active.</param>
        /// <param name="closestDistMeters">Distance to the nearest pursuing unit in meters.</param>
        /// <param name="heatLevel">Current pursuit heat level.</param>
        public void UpdatePoliceSiren(bool active, float closestDistMeters, int heatLevel)
        {
            float safeDist = Mathf.Max(0f, closestDistMeters);
            int safeHeat = Mathf.Max(0, heatLevel);

#if FMOD_ENABLED
            EnsureFmodInstances();
            if (_sirenInstance.isValid())
            {
                _sirenInstance.setParameterByName("Distance", safeDist);
                _sirenInstance.setParameterByName("Heat", safeHeat);
                EnsurePlaying(_sirenInstance, active && safeHeat > 0);
            }
#else
            if (_fallback != null)
            {
                _fallback.UpdateSiren(active, safeDist, safeHeat);
            }
#endif
        }

        /// <summary>
        /// Triggers a Doppler pass-by whoosh for nearby traffic vehicles.
        /// </summary>
        /// <param name="relativeSpeedMph">Relative closing/passing speed in mph.</param>
        /// <param name="panStereo">Stereo pan position in <c>[-1, 1]</c>.</param>
        /// <param name="isTruck"><c>true</c> when passing a heavy truck/semi for heavier weight.</param>
        public void TriggerPassBy(float relativeSpeedMph, float panStereo, bool isTruck = false)
        {
            float safeSpeed = Mathf.Max(0f, relativeSpeedMph);
            float pan = Mathf.Clamp(panStereo, -1f, 1f);

#if FMOD_ENABLED
            if (!string.IsNullOrEmpty(passByEventPath))
            {
                EventInstance inst = RuntimeManager.CreateInstance(passByEventPath);
                if (inst.isValid())
                {
                    inst.setParameterByName("RelativeSpeed", safeSpeed);
                    inst.setParameterByName("Pan", pan);
                    inst.setParameterByName("IsTruck", isTruck ? 1f : 0f);
                    inst.start();
                    inst.release();
                }
            }
#else
            if (_fallback != null)
            {
                _fallback.PlayPassBy(isTruck ? safeSpeed * 1.15f : safeSpeed, pan);
            }
#endif
        }

#if FMOD_ENABLED
        private void EnsureFmodInstances()
        {
            if (_fmodInitialized) return;
            _fmodInitialized = true;

            if (!string.IsNullOrEmpty(ambienceEventPath))
            {
                _ambienceInstance = RuntimeManager.CreateInstance(ambienceEventPath);
            }
            if (!string.IsNullOrEmpty(sirenEventPath))
            {
                _sirenInstance = RuntimeManager.CreateInstance(sirenEventPath);
            }
        }

        private static void EnsurePlaying(EventInstance instance, bool shouldPlay)
        {
            if (!instance.isValid()) return;
            instance.getPlaybackState(out PLAYBACK_STATE state);
            if (shouldPlay && state != PLAYBACK_STATE.PLAYING && state != PLAYBACK_STATE.STARTING)
            {
                instance.start();
            }
            else if (!shouldPlay && (state == PLAYBACK_STATE.PLAYING || state == PLAYBACK_STATE.STARTING))
            {
                instance.stop(STOP_MODE.ALLOWFADEOUT);
            }
        }

        private static void ReleaseInstance(ref EventInstance instance)
        {
            if (!instance.isValid()) return;
            instance.stop(STOP_MODE.IMMEDIATE);
            instance.release();
            instance = default;
        }
#endif
    }
}
