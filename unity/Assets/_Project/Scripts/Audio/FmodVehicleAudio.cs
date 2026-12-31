using UnityEngine;
#if FMOD_ENABLED
using FMOD.Studio;
using FMODUnity;
#endif

namespace SignalTrap.Audio
{
    /// <summary>
    /// FMOD Studio vehicle audio bridge supporting dyno RPM loops, throttle load,
    /// cockpit low-pass snapshots, tunnel slap-back reverb, relay tick-tock clicks,
    /// shift bangs, and turbo flutter. Delegates cleanly to
    /// <see cref="ProceduralFallbackAudio"/> when <c>FMOD_ENABLED</c> is not defined.
    /// </summary>
    public sealed class FmodVehicleAudio : MonoBehaviour
    {
#if FMOD_ENABLED
        [SerializeField] private string engineEventPath = "event:/Vehicles/EngineDyno";
        [SerializeField] private string cockpitSnapshotPath = "snapshot:/CockpitLowPass";
        [SerializeField] private string tunnelSnapshotPath = "snapshot:/TunnelReverb";
        [SerializeField] private string blinkerEventPath = "event:/SFX/BlinkerRelay";
        [SerializeField] private string shiftBangEventPath = "event:/SFX/ShiftBang";
        [SerializeField] private string turboFlutterEventPath = "event:/SFX/TurboFlutter";
        [SerializeField] private string impactEventPath = "event:/SFX/Impact";
        [SerializeField] private string positiveChimeEventPath = "event:/SFX/ChimePositive";
        [SerializeField] private string negativeChimeEventPath = "event:/SFX/ChimeNegative";
        [SerializeField] private string countdownBeepEventPath = "event:/SFX/CountdownBeep";
        [SerializeField] private string countdownGoEventPath = "event:/SFX/CountdownGo";

        private EventInstance _engineInstance;
        private EventInstance _cockpitSnapshot;
        private EventInstance _tunnelSnapshot;
        private bool _fmodInitialized;
#endif

        private ProceduralFallbackAudio _fallback;
        private string _engineConfig = string.Empty;
        private bool _isElectric;
        private bool _muted;

        /// <summary>Gets the active vehicle engine configuration tag.</summary>
        public string EngineConfig => _engineConfig;

        /// <summary>Gets whether the currently configured vehicle is electric.</summary>
        public bool IsElectric => _isElectric;

        /// <summary>Gets whether vehicle audio output is muted.</summary>
        public bool IsMuted => _muted;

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
            ReleaseInstance(ref _engineInstance);
            ReleaseInstance(ref _cockpitSnapshot);
            ReleaseInstance(ref _tunnelSnapshot);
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
            if (_fallback != null)
            {
                _fallback.Muted = _muted;
            }
        }

        /// <summary>
        /// Configures the engine bank or procedural cues for the active vehicle.
        /// </summary>
        /// <param name="engineConfig">Engine configuration label (e.g., <c>I4</c>, <c>V8</c>, <c>EV</c>).</param>
        /// <param name="isElectric"><c>true</c> for electric drivetrains without shift bangs or turbo flutter.</param>
        public void ConfigureVehicle(string engineConfig, bool isElectric)
        {
            _engineConfig = engineConfig ?? string.Empty;
            _isElectric = isElectric;

#if FMOD_ENABLED
            EnsureFmodInstances();
            if (_engineInstance.isValid())
            {
                if (!string.IsNullOrEmpty(_engineConfig))
                {
                    _engineInstance.setParameterByNameWithLabel("EngineConfig", _engineConfig);
                }
                _engineInstance.setParameterByName("IsElectric", _isElectric ? 1f : 0f);
            }
#endif
        }

        /// <summary>
        /// Updates continuous engine dyno, throttle load, cockpit filtering, and tunnel reverb states.
        /// </summary>
        public void UpdateTelemetry(
            float speedMph,
            float rpmNormalized,
            float throttleLoad,
            int gear,
            bool braking,
            bool nitroActive,
            bool isCockpitOrDashcam,
            bool inTunnel)
        {
#if FMOD_ENABLED
            EnsureFmodInstances();
            if (_engineInstance.isValid())
            {
                _engineInstance.setVolume(_muted ? 0f : 1f);
                _engineInstance.setParameterByName("SpeedMph", Mathf.Max(0f, speedMph));
                _engineInstance.setParameterByName("RPM", Mathf.Clamp01(rpmNormalized));
                _engineInstance.setParameterByName("ThrottleLoad", Mathf.Clamp01(throttleLoad));
                _engineInstance.setParameterByName("Gear", gear);
                _engineInstance.setParameterByName("Braking", braking ? 1f : 0f);
                _engineInstance.setParameterByName("Nitro", nitroActive ? 1f : 0f);
                _engineInstance.setParameterByName("IsElectric", _isElectric ? 1f : 0f);
                EnsurePlaying(_engineInstance, !_muted);
            }

            SetSnapshotActive(_cockpitSnapshot, isCockpitOrDashcam && !_muted);
            SetSnapshotActive(_tunnelSnapshot, inTunnel && !_muted);
#else
            if (_fallback == null) return;
            float timeScale = Time.timeScale > 0.01f ? Time.timeScale : 1f;
            _fallback.UpdateEngineState(
                active: true,
                rpmNorm: rpmNormalized,
                throttleLoad: throttleLoad,
                speedMph: speedMph,
                tireSlip: braking ? 0.35f : 0f,
                nitroActive: nitroActive,
                wetSurface: false,
                cabinFilter: isCockpitOrDashcam,
                inTunnel: inTunnel,
                timeScale: timeScale);
#endif
        }

        /// <summary>Plays a turn-signal relay click (tick on high phase, tock on low phase).</summary>
        /// <param name="onPhase"><c>true</c> for tick phase; <c>false</c> for tock phase.</param>
        public void PlayBlinkerClick(bool onPhase)
        {
            if (_muted) return;
#if FMOD_ENABLED
            PlayParameterizedOneShot(blinkerEventPath, "Phase", onPhase ? 1f : 0f);
#else
            if (_fallback != null) _fallback.PlayBlinkerClick(onPhase);
#endif
        }

        /// <summary>Plays an exhaust shift bang for non-electric vehicles.</summary>
        public void PlayShiftBang()
        {
            if (_muted || _isElectric) return;
#if FMOD_ENABLED
            if (!string.IsNullOrEmpty(shiftBangEventPath))
            {
                RuntimeManager.PlayOneShot(shiftBangEventPath);
            }
#else
            if (_fallback != null) _fallback.PlayShiftPop();
#endif
        }

        /// <summary>Plays turbo flutter lift-off modulation for non-electric vehicles.</summary>
        /// <param name="intensity">Normalized intensity in <c>[0, 1]</c>.</param>
        public void PlayTurboFlutter(float intensity = 1f)
        {
            if (_muted || _isElectric) return;
            float clamped = Mathf.Clamp01(intensity);
#if FMOD_ENABLED
            PlayParameterizedOneShot(turboFlutterEventPath, "Intensity", clamped);
#else
            if (_fallback != null) _fallback.PlayTurboFlutter(clamped);
#endif
        }

        /// <summary>Plays a velocity-scaled collision impact with stereo panning.</summary>
        /// <param name="normalizedImpulse">Normalized impact strength in <c>[0, 1]</c>.</param>
        /// <param name="panStereo">Stereo pan position in <c>[-1, 1]</c>.</param>
        public void PlayImpact(float normalizedImpulse, float panStereo = 0f)
        {
            if (_muted) return;
            float clamped = Mathf.Clamp01(normalizedImpulse);
            float pan = Mathf.Clamp(panStereo, -1f, 1f);
#if FMOD_ENABLED
            if (!string.IsNullOrEmpty(impactEventPath))
            {
                EventInstance inst = RuntimeManager.CreateInstance(impactEventPath);
                if (inst.isValid())
                {
                    inst.setParameterByName("Impulse", clamped);
                    inst.setParameterByName("Pan", pan);
                    inst.start();
                    inst.release();
                }
            }
#else
            if (_fallback != null) _fallback.PlayImpact(clamped, pan);
#endif
        }

        /// <summary>Plays a positive or negative UI/gameplay feedback chime.</summary>
        /// <param name="positive"><c>true</c> for positive feedback; <c>false</c> for warning/negative feedback.</param>
        public void PlayChime(bool positive)
        {
            if (_muted) return;
#if FMOD_ENABLED
            string path = positive ? positiveChimeEventPath : negativeChimeEventPath;
            if (!string.IsNullOrEmpty(path))
            {
                RuntimeManager.PlayOneShot(path);
            }
#else
            if (_fallback == null) return;
            if (positive) _fallback.PlayPositiveChime();
            else _fallback.PlayNegativeChime();
#endif
        }

        /// <summary>Plays a race start countdown tick or GO cue.</summary>
        /// <param name="isGo"><c>true</c> for GO tone; <c>false</c> for countdown beep.</param>
        public void PlayCountdown(bool isGo)
        {
            if (_muted) return;
#if FMOD_ENABLED
            string path = isGo ? countdownGoEventPath : countdownBeepEventPath;
            if (!string.IsNullOrEmpty(path))
            {
                RuntimeManager.PlayOneShot(path);
            }
#else
            if (_fallback != null) _fallback.PlayCountdown(isGo);
#endif
        }

        /// <summary>Mutes or unmutes vehicle audio output.</summary>
        /// <param name="muted"><c>true</c> to mute; <c>false</c> to unmute.</param>
        public void SetMuted(bool muted)
        {
            _muted = muted;
            if (_fallback != null)
            {
                _fallback.Muted = muted;
            }
#if FMOD_ENABLED
            if (_engineInstance.isValid())
            {
                _engineInstance.setVolume(muted ? 0f : 1f);
            }
            if (muted)
            {
                SetSnapshotActive(_cockpitSnapshot, false);
                SetSnapshotActive(_tunnelSnapshot, false);
            }
#endif
        }

#if FMOD_ENABLED
        private void EnsureFmodInstances()
        {
            if (_fmodInitialized) return;
            _fmodInitialized = true;

            if (!string.IsNullOrEmpty(engineEventPath))
            {
                _engineInstance = RuntimeManager.CreateInstance(engineEventPath);
            }
            if (!string.IsNullOrEmpty(cockpitSnapshotPath))
            {
                _cockpitSnapshot = RuntimeManager.CreateInstance(cockpitSnapshotPath);
            }
            if (!string.IsNullOrEmpty(tunnelSnapshotPath))
            {
                _tunnelSnapshot = RuntimeManager.CreateInstance(tunnelSnapshotPath);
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

        private static void SetSnapshotActive(EventInstance snapshot, bool active)
        {
            EnsurePlaying(snapshot, active);
        }

        private static void PlayParameterizedOneShot(string path, string parameterName, float value)
        {
            if (string.IsNullOrEmpty(path)) return;
            EventInstance inst = RuntimeManager.CreateInstance(path);
            if (!inst.isValid()) return;
            inst.setParameterByName(parameterName, value);
            inst.start();
            inst.release();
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
