using UnityEngine;

namespace SignalTrap.Audio
{
    /// <summary>
    /// Pure Unity AudioSource procedural synthesizer fallback used when FMOD Studio
    /// (<c>FMOD_ENABLED</c>) is not yet imported into the project.
    /// Pre-generates all PCM AudioClips once in <see cref="Initialize"/> for zero-GC runtime updates.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class ProceduralFallbackAudio : MonoBehaviour
    {
        private const int SampleRate = 22050;
        private const int OneShotPoolSize = 6;

        [Header("Master Levels")]
        [Range(0f, 1f)] [SerializeField] private float masterVolume = 0.85f;
        [Range(0f, 1f)] [SerializeField] private float engineVolume = 0.72f;
        [Range(0f, 1f)] [SerializeField] private float sfxVolume = 0.85f;
        [Range(0f, 1f)] [SerializeField] private float ambienceVolume = 0.55f;

        private AudioSource engineSource;
        private AudioSource turboSource;
        private AudioSource roadHissSource;
        private AudioSource sirenSource;
        private AudioSource[] oneShotPool;
        private AudioLowPassFilter cabinLowPass;
        private AudioReverbFilter tunnelReverb;
        private int oneShotCursor;

        private AudioClip engineLoopClip;
        private AudioClip turboWhineClip;
        private AudioClip noiseLoopClip;
        private AudioClip sirenLoopClip;
        private AudioClip blinkerTickClip;
        private AudioClip blinkerTockClip;
        private AudioClip shiftPopClip;
        private AudioClip turboFlutterClip;
        private AudioClip hornClip;
        private AudioClip impactClip;
        private AudioClip passByClip;
        private AudioClip chimeGoodClip;
        private AudioClip chimeBadClip;
        private AudioClip countdownBeepClip;
        private AudioClip countdownGoClip;

        private bool initialized;
        private bool muted;
        private float targetCutoffHz = 22000f;
        private float currentCutoffHz = 22000f;
        private float currentTunnelMix;
        private float targetTunnelMix;
        private float slowMoScale = 1f;
        private float lastHornPlayTime = -10f;

        /// <summary>Gets or sets global mute state.</summary>
        public bool Muted
        {
            get => muted;
            set
            {
                muted = value;
                if (engineSource != null) engineSource.mute = value;
                if (turboSource != null) turboSource.mute = value;
                if (roadHissSource != null) roadHissSource.mute = value;
                if (sirenSource != null) sirenSource.mute = value;
            }
        }

        /// <summary>Sets normalized volume sliders.</summary>
        public void SetVolumes(float master, float engine, float sfx, float ambience)
        {
            masterVolume = Mathf.Clamp01(master);
            engineVolume = Mathf.Clamp01(engine);
            sfxVolume = Mathf.Clamp01(sfx);
            ambienceVolume = Mathf.Clamp01(ambience);
        }

        /// <summary>Initializes synthesized AudioClips and dedicated AudioSources (safe to call multiple times).</summary>
        public void Initialize()
        {
            if (initialized) return;
            initialized = true;

            cabinLowPass = gameObject.GetComponent<AudioLowPassFilter>();
            if (cabinLowPass == null) cabinLowPass = gameObject.AddComponent<AudioLowPassFilter>();
            cabinLowPass.cutoffFrequency = 22000f;
            cabinLowPass.lowpassResonanceQ = 1.0f;

            tunnelReverb = gameObject.GetComponent<AudioReverbFilter>();
            if (tunnelReverb == null) tunnelReverb = gameObject.AddComponent<AudioReverbFilter>();
            tunnelReverb.reverbPreset = AudioReverbPreset.Tunnel;
            tunnelReverb.dryLevel = 0f;
            tunnelReverb.room = -10000f;

            BuildClips();

            engineSource = CreateLoopSource("EngineLoop", engineLoopClip, 0.0f);
            turboSource = CreateLoopSource("TurboWhineLoop", turboWhineClip, 0.0f);
            roadHissSource = CreateLoopSource("RoadHissLoop", noiseLoopClip, 0.0f);
            sirenSource = CreateLoopSource("PoliceSirenLoop", sirenLoopClip, 0.0f);

            oneShotPool = new AudioSource[OneShotPoolSize];
            for (int i = 0; i < OneShotPoolSize; i++)
            {
                AudioSource src = gameObject.AddComponent<AudioSource>();
                src.playOnAwake = false;
                src.loop = false;
                src.spatialBlend = 0f;
                src.bypassReverbZones = false;
                oneShotPool[i] = src;
            }
        }

        private void Awake()
        {
            Initialize();
        }

        private void OnDestroy()
        {
            DestroyClip(ref engineLoopClip);
            DestroyClip(ref turboWhineClip);
            DestroyClip(ref noiseLoopClip);
            DestroyClip(ref sirenLoopClip);
            DestroyClip(ref blinkerTickClip);
            DestroyClip(ref blinkerTockClip);
            DestroyClip(ref shiftPopClip);
            DestroyClip(ref turboFlutterClip);
            DestroyClip(ref hornClip);
            DestroyClip(ref impactClip);
            DestroyClip(ref passByClip);
            DestroyClip(ref chimeGoodClip);
            DestroyClip(ref chimeBadClip);
            DestroyClip(ref countdownBeepClip);
            DestroyClip(ref countdownGoClip);
        }

        private static void DestroyClip(ref AudioClip clip)
        {
            if (clip != null)
            {
                Destroy(clip);
                clip = null;
            }
        }

        private AudioSource CreateLoopSource(string label, AudioClip clip, float initialVolume)
        {
            AudioSource src = gameObject.AddComponent<AudioSource>();
            src.name = label;
            src.clip = clip;
            src.loop = true;
            src.playOnAwake = false;
            src.spatialBlend = 0f;
            src.volume = initialVolume;
            src.mute = muted;
            if (clip != null) src.Play();
            return src;
        }

        /// <summary>Updates continuous engine, turbo, road/wet tire hiss, and filter states.</summary>
        public void UpdateEngineState(
            bool active,
            float rpmNorm,
            float throttleLoad,
            float speedMph,
            float tireSlip,
            bool nitroActive,
            bool wetSurface,
            bool cabinFilter,
            bool inTunnel,
            float timeScale)
        {
            if (!initialized) Initialize();

            slowMoScale = Mathf.Clamp(timeScale, 0.25f, 1.0f);
            float rpm = Mathf.Clamp01(rpmNorm);
            float load = Mathf.Clamp01(throttleLoad);
            float speedFrac = Mathf.Clamp01(speedMph / 180f);

            if (engineSource != null)
            {
                float targetPitch = (0.58f + rpm * 1.48f + (nitroActive ? 0.14f : 0f)) * Mathf.Lerp(0.60f, 1.0f, slowMoScale);
                float targetVol = active && !muted
                    ? masterVolume * engineVolume * Mathf.Lerp(0.28f, 0.78f, load * 0.65f + rpm * 0.35f) * (nitroActive ? 1.15f : 1.0f)
                    : 0f;
                engineSource.pitch = Mathf.Lerp(engineSource.pitch, targetPitch, 0.25f);
                engineSource.volume = Mathf.Lerp(engineSource.volume, Mathf.Clamp01(targetVol), 0.22f);
            }

            if (turboSource != null)
            {
                float boostFactor = Mathf.Clamp01((rpm - 0.45f) * 1.8f) * load;
                float turboVol = active && !muted
                    ? masterVolume * engineVolume * (boostFactor * 0.18f + (nitroActive ? 0.20f : 0f))
                    : 0f;
                turboSource.pitch = Mathf.Lerp(turboSource.pitch, (0.85f + rpm * 1.1f + (nitroActive ? 0.35f : 0f)) * Mathf.Lerp(0.65f, 1f, slowMoScale), 0.2f);
                turboSource.volume = Mathf.Lerp(turboSource.volume, Mathf.Clamp01(turboVol), 0.2f);
            }

            if (roadHissSource != null)
            {
                float wetMult = wetSurface ? 1.55f : 0.70f;
                float slipBoost = Mathf.Clamp01(tireSlip) * 0.45f;
                float hissVol = active && !muted
                    ? masterVolume * ambienceVolume * Mathf.Clamp01(speedFrac * 0.42f * wetMult + slipBoost * 0.35f)
                    : 0f;
                roadHissSource.pitch = Mathf.Lerp(roadHissSource.pitch, (0.65f + speedFrac * 0.75f + slipBoost * 0.25f) * Mathf.Lerp(0.65f, 1f, slowMoScale), 0.18f);
                roadHissSource.volume = Mathf.Lerp(roadHissSource.volume, Mathf.Clamp01(hissVol), 0.18f);
            }

            targetCutoffHz = cabinFilter ? 1850f : 22000f;
            if (slowMoScale < 0.85f)
            {
                targetCutoffHz = Mathf.Min(targetCutoffHz, Mathf.Lerp(950f, 6500f, slowMoScale));
            }
            targetTunnelMix = inTunnel ? 1f : 0f;

            currentCutoffHz = Mathf.Lerp(currentCutoffHz, targetCutoffHz, 0.15f);
            currentTunnelMix = Mathf.Lerp(currentTunnelMix, targetTunnelMix, 0.10f);

            if (cabinLowPass != null)
            {
                cabinLowPass.cutoffFrequency = currentCutoffHz;
            }
            if (tunnelReverb != null)
            {
                tunnelReverb.room = Mathf.Lerp(-10000f, -220f, currentTunnelMix);
                tunnelReverb.decayTime = Mathf.Lerp(0.4f, 2.3f, currentTunnelMix);
            }
        }

        /// <summary>Updates police siren oscillation volume & Doppler pitch based on distance and heat.</summary>
        public void UpdateSiren(bool active, float closestDistanceMeters, int heatLevel)
        {
            if (!initialized) Initialize();
            if (sirenSource == null) return;

            if (!active || muted || heatLevel <= 0 || closestDistanceMeters > 160f)
            {
                sirenSource.volume = Mathf.Lerp(sirenSource.volume, 0f, 0.14f);
                return;
            }

            float prox = Mathf.Clamp01(1f - closestDistanceMeters / 150f);
            float vol = masterVolume * sfxVolume * (0.08f + prox * prox * 0.34f);
            float pitch = (0.92f + heatLevel * 0.05f + prox * 0.08f) * Mathf.Lerp(0.65f, 1.0f, slowMoScale);
            sirenSource.volume = Mathf.Lerp(sirenSource.volume, vol, 0.18f);
            sirenSource.pitch = Mathf.Lerp(sirenSource.pitch, pitch, 0.2f);
        }

        /// <summary>Plays a crisp dry turn-signal relay click (tick or tock).</summary>
        public void PlayBlinkerClick(bool onPhase)
        {
            PlayOneShot(onPhase ? blinkerTickClip : blinkerTockClip, 0.42f, onPhase ? 1.02f : 0.96f, 0f);
        }

        /// <summary>Plays an exhaust upshift pop.</summary>
        public void PlayShiftPop()
        {
            PlayOneShot(shiftPopClip, 0.52f, Random.Range(0.94f, 1.08f), 0f);
        }

        /// <summary>Plays turbo flutter stututu on throttle lift-off.</summary>
        public void PlayTurboFlutter(float intensity = 1f)
        {
            PlayOneShot(turboFlutterClip, 0.38f * Mathf.Clamp01(intensity), Random.Range(0.96f, 1.06f), 0f);
        }

        /// <summary>Plays dual-tone automotive horn.</summary>
        public void PlayHorn()
        {
            if (Time.unscaledTime - lastHornPlayTime < 0.24f) return;
            lastHornPlayTime = Time.unscaledTime;
            PlayOneShot(hornClip, 0.48f, 1.0f, 0f);
        }

        /// <summary>Plays a velocity-scaled impact thud/scrape with stereo panning.</summary>
        public void PlayImpact(float normalizedImpulse, float panStereo = 0f)
        {
            float clamped = Mathf.Clamp01(normalizedImpulse);
            float pitch = Mathf.Lerp(1.18f, 0.72f, clamped) * Mathf.Lerp(0.62f, 1f, slowMoScale);
            PlayOneShot(impactClip, Mathf.Lerp(0.28f, 0.85f, clamped), pitch, panStereo);
        }

        /// <summary>Plays a quick stereo Doppler whoosh when passing traffic at high speed.</summary>
        public void PlayPassBy(float relativeSpeedMph, float panStereo)
        {
            float intensity = Mathf.Clamp01(relativeSpeedMph / 110f);
            float pitch = Mathf.Lerp(0.82f, 1.35f, intensity) * Mathf.Lerp(0.68f, 1f, slowMoScale);
            PlayOneShot(passByClip, 0.22f + intensity * 0.28f, pitch, panStereo);
        }

        /// <summary>Plays a positive feedback chime (clean merge, pickup, bait success).</summary>
        public void PlayPositiveChime()
        {
            PlayOneShot(chimeGoodClip, 0.45f, 1.0f, 0f);
        }

        /// <summary>Plays a warning/negative chime (missed exit, petty block).</summary>
        public void PlayNegativeChime()
        {
            PlayOneShot(chimeBadClip, 0.40f, 0.95f, 0f);
        }

        /// <summary>Plays race countdown tick or GO signal.</summary>
        public void PlayCountdown(bool isGo)
        {
            PlayOneShot(isGo ? countdownGoClip : countdownBeepClip, 0.50f, 1.0f, 0f);
        }

        private void PlayOneShot(AudioClip clip, float volumeScale, float pitch, float panStereo)
        {
            if (muted || clip == null) return;
            if (!initialized) Initialize();
            if (oneShotPool == null || oneShotPool.Length == 0) return;

            AudioSource src = oneShotPool[oneShotCursor];
            oneShotCursor = (oneShotCursor + 1) % oneShotPool.Length;
            src.panStereo = Mathf.Clamp(panStereo, -0.95f, 0.95f);
            src.pitch = Mathf.Clamp(pitch, 0.4f, 2.2f);
            src.volume = Mathf.Clamp01(masterVolume * sfxVolume * volumeScale);
            src.clip = clip;
            src.Play();
        }

        private void BuildClips()
        {
            engineLoopClip = CreateEngineLoopClip();
            turboWhineClip = CreateTurboWhineClip();
            noiseLoopClip = CreateFilteredNoiseClip("RoadHiss", 2.0f);
            sirenLoopClip = CreateSirenLoopClip();
            blinkerTickClip = CreateBlinkerClickClip(true);
            blinkerTockClip = CreateBlinkerClickClip(false);
            shiftPopClip = CreateShiftPopClip();
            turboFlutterClip = CreateTurboFlutterClip();
            hornClip = CreateHornClip();
            impactClip = CreateImpactClip();
            passByClip = CreatePassByClip();
            chimeGoodClip = CreateChimeClip(true);
            chimeBadClip = CreateChimeClip(false);
            countdownBeepClip = CreateBeepClip(660f, 0.14f);
            countdownGoClip = CreateBeepClip(990f, 0.28f);
        }

        private static AudioClip CreateEngineLoopClip()
        {
            // Seamless integer-cycle harmonic saw/pulse mix around ~110 Hz base
            const float baseFreq = 110f;
            const int cycles = 44;
            int length = Mathf.RoundToInt(SampleRate * cycles / baseFreq);
            float[] data = new float[length];
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float phase = Mathf.Repeat(t * baseFreq, 1f);
                float sub = Mathf.Sin(2f * Mathf.PI * baseFreq * 0.5f * t) * 0.42f;
                float fund = Mathf.Sin(2f * Mathf.PI * baseFreq * t) * 0.34f;
                float h2 = Mathf.Sin(2f * Mathf.PI * baseFreq * 2f * t) * 0.20f;
                float h3 = Mathf.Sin(2f * Mathf.PI * baseFreq * 3f * t) * 0.11f;
                float grit = (phase * 2f - 1f) * 0.16f;
                data[i] = Mathf.Clamp((sub + fund + h2 + h3 + grit) * 0.72f, -1f, 1f);
            }
            AudioClip clip = AudioClip.Create("ProcEngineLoop", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateTurboWhineClip()
        {
            const float freq = 1480f;
            int length = Mathf.RoundToInt(SampleRate * 0.5f);
            float[] data = new float[length];
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                data[i] = (Mathf.Sin(2f * Mathf.PI * freq * t) * 0.7f + Mathf.Sin(2f * Mathf.PI * freq * 1.5f * t) * 0.25f) * 0.5f;
            }
            AudioClip clip = AudioClip.Create("ProcTurboWhine", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateFilteredNoiseClip(string name, float duration)
        {
            int length = Mathf.RoundToInt(SampleRate * duration);
            float[] data = new float[length];
            System.Random rng = new System.Random(1337);
            float lp = 0f;
            for (int i = 0; i < length; i++)
            {
                float white = (float)(rng.NextDouble() * 2.0 - 1.0);
                lp += (white - lp) * 0.18f;
                data[i] = lp * 0.85f;
            }
            // Crossfade tail into head for click-free loop
            int fade = SampleRate / 20;
            for (int i = 0; i < fade; i++)
            {
                float w = (float)i / fade;
                data[i] = Mathf.Lerp(data[length - fade + i], data[i], w);
            }
            AudioClip clip = AudioClip.Create(name, length - fade, 1, SampleRate, false);
            float[] trimmed = new float[length - fade];
            System.Array.Copy(data, trimmed, trimmed.Length);
            clip.SetData(trimmed, 0);
            return clip;
        }

        private static AudioClip CreateSirenLoopClip()
        {
            const float duration = 1.6f;
            int length = Mathf.RoundToInt(SampleRate * duration);
            float[] data = new float[length];
            float phase = 0f;
            for (int i = 0; i < length; i++)
            {
                float norm = (float)i / length;
                float mod = 0.5f - 0.5f * Mathf.Cos(norm * 2f * Mathf.PI);
                float freq = Mathf.Lerp(640f, 1180f, mod);
                phase += (2f * Mathf.PI * freq) / SampleRate;
                float tone = Mathf.Sin(phase) * 0.65f + Mathf.Sin(phase * 2f) * 0.22f;
                data[i] = tone * 0.55f;
            }
            AudioClip clip = AudioClip.Create("ProcSirenLoop", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateBlinkerClickClip(bool isOn)
        {
            int length = Mathf.RoundToInt(SampleRate * 0.045f);
            float[] data = new float[length];
            float f = isOn ? 1480f : 1120f;
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Exp(-t * 140f);
                float click = Mathf.Sin(2f * Mathf.PI * f * t) * 0.7f + Mathf.Sin(2f * Mathf.PI * (f * 2.4f) * t) * 0.3f;
                data[i] = click * env * 0.85f;
            }
            AudioClip clip = AudioClip.Create(isOn ? "BlinkerTick" : "BlinkerTock", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateShiftPopClip()
        {
            int length = Mathf.RoundToInt(SampleRate * 0.14f);
            float[] data = new float[length];
            System.Random rng = new System.Random(42);
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Exp(-t * 36f);
                float thump = Mathf.Sin(2f * Mathf.PI * Mathf.Lerp(160f, 52f, t / 0.14f) * t) * 0.72f;
                float crack = (float)(rng.NextDouble() * 2.0 - 1.0) * 0.48f * Mathf.Exp(-t * 75f);
                data[i] = Mathf.Clamp((thump + crack) * env, -1f, 1f);
            }
            AudioClip clip = AudioClip.Create("ShiftPop", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateTurboFlutterClip()
        {
            int length = Mathf.RoundToInt(SampleRate * 0.32f);
            float[] data = new float[length];
            System.Random rng = new System.Random(99);
            float lp = 0f;
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Exp(-t * 8.5f);
                float flutter = 0.5f + 0.5f * Mathf.Sin(2f * Mathf.PI * 18f * t);
                float n = (float)(rng.NextDouble() * 2.0 - 1.0);
                lp += (n - lp) * 0.32f;
                float chirp = Mathf.Sin(2f * Mathf.PI * 2200f * t) * 0.25f;
                data[i] = (lp * 0.75f + chirp) * flutter * env * 0.85f;
            }
            AudioClip clip = AudioClip.Create("TurboFlutter", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateHornClip()
        {
            int length = Mathf.RoundToInt(SampleRate * 0.36f);
            float[] data = new float[length];
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Clamp01(t * 60f) * Mathf.Clamp01((0.36f - t) * 35f);
                float toneA = Mathf.Sin(2f * Mathf.PI * 415f * t) + 0.35f * Mathf.Sin(2f * Mathf.PI * 830f * t);
                float toneB = Mathf.Sin(2f * Mathf.PI * 523f * t) + 0.35f * Mathf.Sin(2f * Mathf.PI * 1046f * t);
                data[i] = (toneA + toneB) * 0.26f * env;
            }
            AudioClip clip = AudioClip.Create("CarHorn", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateImpactClip()
        {
            int length = Mathf.RoundToInt(SampleRate * 0.28f);
            float[] data = new float[length];
            System.Random rng = new System.Random(777);
            float lp = 0f;
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Exp(-t * 16f);
                float sub = Mathf.Sin(2f * Mathf.PI * Mathf.Lerp(130f, 38f, t / 0.28f) * t);
                float crunch = (float)(rng.NextDouble() * 2.0 - 1.0);
                lp += (crunch - lp) * 0.42f;
                data[i] = Mathf.Clamp((sub * 0.72f + lp * 0.65f) * env, -1f, 1f);
            }
            AudioClip clip = AudioClip.Create("ImpactThud", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreatePassByClip()
        {
            int length = Mathf.RoundToInt(SampleRate * 0.36f);
            float[] data = new float[length];
            System.Random rng = new System.Random(555);
            float lp = 0f;
            for (int i = 0; i < length; i++)
            {
                float u = (float)i / length;
                float bell = Mathf.Sin(u * Mathf.PI);
                float coeff = Mathf.Lerp(0.08f, 0.38f, bell);
                float n = (float)(rng.NextDouble() * 2.0 - 1.0);
                lp += (n - lp) * coeff;
                data[i] = lp * bell * bell * 0.9f;
            }
            AudioClip clip = AudioClip.Create("TrafficPassBy", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateChimeClip(bool positive)
        {
            int length = Mathf.RoundToInt(SampleRate * 0.28f);
            float[] data = new float[length];
            float f0 = positive ? 587.33f : 311.13f;
            float f1 = positive ? 880.0f : 233.08f;
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float freq = t < 0.10f ? f0 : f1;
                float env = Mathf.Exp(-t * 10f);
                data[i] = Mathf.Sin(2f * Mathf.PI * freq * t) * 0.55f * env;
            }
            AudioClip clip = AudioClip.Create(positive ? "ChimeGood" : "ChimeBad", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip CreateBeepClip(float freq, float duration)
        {
            int length = Mathf.RoundToInt(SampleRate * duration);
            float[] data = new float[length];
            for (int i = 0; i < length; i++)
            {
                float t = (float)i / SampleRate;
                float env = Mathf.Clamp01(t * 80f) * Mathf.Exp(-t * 10f);
                data[i] = Mathf.Sin(2f * Mathf.PI * freq * t) * 0.55f * env;
            }
            AudioClip clip = AudioClip.Create("CountdownBeep", length, 1, SampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }
    }
}
