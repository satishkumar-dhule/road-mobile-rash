using System;
using System.Collections.Generic;
using SignalTrap.Audio;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    public enum RaceSessionState
    {
        Idle,
        Countdown,
        Racing,
        Paused,
        WreckedSlowMo,
        BustedSlowMo,
        Finished,
        Wrecked,
        Busted
    }

    public enum BaitTutorialStage
    {
        None,
        PromptSignal,
        PromptFakeOut,
        PromptExit,
        Completed
    }

    /// <summary>
    /// Immutable summary produced at race end for progression, telemetry, and UI results bridge.
    /// </summary>
    public readonly struct RaceSessionResult
    {
        public readonly bool Victory;
        public readonly string EndReason;
        public readonly string BiomeId;
        public readonly int CashEarned;
        public readonly int Score;
        public readonly int BaitedCount;
        public readonly int ExitsCleared;
        public readonly int ExitsMissed;
        public readonly int TakedownCount;
        public readonly int NearMissCount;
        public readonly float ElapsedSec;
        public readonly float AvgFps;
        public readonly int RatingDelta;

        public RaceSessionResult(
            bool victory,
            string endReason,
            string biomeId,
            int cashEarned,
            int score,
            int baitedCount,
            int exitsCleared,
            int exitsMissed,
            int takedownCount,
            int nearMissCount,
            float elapsedSec,
            float avgFps,
            int ratingDelta)
        {
            Victory = victory;
            EndReason = endReason ?? string.Empty;
            BiomeId = biomeId ?? string.Empty;
            CashEarned = cashEarned;
            Score = score;
            BaitedCount = baitedCount;
            ExitsCleared = exitsCleared;
            ExitsMissed = exitsMissed;
            TakedownCount = takedownCount;
            NearMissCount = nearMissCount;
            ElapsedSec = elapsedSec;
            AvgFps = avgFps;
            RatingDelta = ratingDelta;
        }
    }

    /// <summary>
    /// 60 Hz <c>FixedUpdate</c> race orchestrator coordinating pools, Signal Trap AI, event bus,
    /// vehicle physics, views, camera rig, weather, audio, pickups, heat/bust timers, slow-mo,
    /// pause/resume/restart, and first-run rigged bait tutorial state.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class RaceSessionController : MonoBehaviour
    {
        private const float BlinkCycleIntervalSec = 0.38f;
        private const float CountdownDurationSec = 3.0f;
        private const float ReactionPipDurationSec = 1.8f;
        private const float ExitStampDurationSec = 2.0f;
        private const float FakeOutSlowMoSec = 0.22f;
        private const float FakeOutSlowMoScale = 0.55f;
        private const float TelemetryEmitIntervalSec = 0.08f;

        private const string CueBlockerLeft = "BLOCKER ON LEFT";
        private const string CueBlockerRight = "BLOCKER ON RIGHT";
        private const string CueBaited = "BAITED!";
        private const string LabelNearMiss = "NEAR MISS";
        private const string LabelVaultOver = "VAULT OVER";
        private const string LabelTakedown = "TAKEDOWN";
        private const string LabelEvaded = "EVADED";
        private const string LabelNitro = "NITRO REFILL";
        private const string LabelRepair = "REPAIR";
        private const string LabelStealth = "STEALTH";

        [Header("Scene References")]
        [SerializeField] private PlayerInputController inputController;
        [SerializeField] private VehicleController vehicleController;
        [SerializeField] private RoadSplineGenerator roadGenerator;
        [SerializeField] private TrafficViewPool trafficViewPool;
        [SerializeField] private PoliceViewPool policeViewPool;
        [SerializeField] private LiveViewCameraRig cameraRig;
        [SerializeField] private WeatherController weatherController;
        [SerializeField] private FmodVehicleAudio fmodVehicleAudio;
        [SerializeField] private FmodAmbienceBridge fmodAmbienceBridge;
        [SerializeField] private ProceduralFallbackAudio fallbackAudio;

        [Header("Default Session Assets (Optional)")]
        [SerializeField] private BiomeTrackDef defaultTrack;
        [SerializeField] private BiomeDef defaultBiome;
        [SerializeField] private VehicleDef defaultVehicle;
        [SerializeField] private RashDifficulty defaultDifficulty = RashDifficulty.Street;
        [SerializeField, Min(1)] private int totalLaps = HighwayConstants.DefaultTotalLaps;
        [SerializeField] private bool autoStartOnAwake;
        [SerializeField] private bool enableBaitTutorialByDefault;

        private readonly SignalTrapEventBus _eventBus = new SignalTrapEventBus();
        private readonly TrafficCarPool _trafficPool = new TrafficCarPool(HighwayConstants.TrafficPoolCapacity);
        private readonly PoliceInterceptorPool _policePool = new PoliceInterceptorPool(HighwayConstants.PolicePoolCapacity);
        private readonly NitroPickup[] _pickups = new NitroPickup[HighwayConstants.NitroPickupCapacity];
        private readonly List<NitroPickup> _pickupSnapshot = new List<NitroPickup>(HighwayConstants.NitroPickupCapacity);
        private readonly float[] _prevTrafficDz = new float[HighwayConstants.TrafficPoolCapacity + 4];
        private readonly int[] _prevTrafficIds = new int[HighwayConstants.TrafficPoolCapacity + 4];
        private readonly System.Random _pickupRng = new System.Random(2026);
        private readonly System.Random _exitRng = new System.Random(4242);

        // Pre-cached callbacks to keep FixedUpdate strictly zero-GC
        private Action<TrafficCar> _onTrafficVaultOver;
        private Action<TrafficCar> _onTrafficEngaged;
        private Action<TrafficCar> _onTrafficBaited;
        private Action<TrafficCar, float> _onTrafficCollision;
        private Action<TrafficCar> _onTrafficNearMiss;
        private Action<PoliceUnit> _onPoliceTakedown;
        private Action<PoliceUnit, int, float> _onPoliceImpact;
        private Action _onPoliceEvadedAll;

        private RaceSessionState _state = RaceSessionState.Idle;
        private RaceSessionState _stateBeforePause = RaceSessionState.Racing;
        private SignalTrapTelemetry _telemetry;
        private ExitObjective? _activeExit;
        private PettyReactionPip? _activePip;
        private ExitResultStamp? _activeExitStamp;
        private SignalTrapConfig _trapConfig = SignalTrapConfig.Default;

        private BiomeTrackDef _activeTrack;
        private BiomeDef _activeBiome;
        private VehicleDef _activeVehicle;
        private TrackDefDto _activeTrackDto;
        private RashDifficulty _activeDifficulty = RashDifficulty.Street;
        private DifficultyStats _diffStats;
        private string _activeBiomeId = "coastal_highway";

        private int _exitSeq;
        private int _currentLap = 1;
        private int _currentSector = 1;
        private int _score;
        private int _cashEarned;
        private int _nearMissCount;
        private int _takedownCount;
        private int _baitedCount;
        private int _exitsCleared;
        private int _exitsMissed;
        private int _activeBlockerCount;
        private int _lastCountdownWholeSec = -1;
        private float _countdownRemaining;
        private float _elapsedRaceSec;
        private float _fpsSampleAccum;
        private int _fpsSampleFrames;
        private float _prevPlayerZ;
        private float _bustProgress01;
        private float _blinkTimer;
        private bool _blinkOn;
        private float _slowMoTimer;
        private float _fakeOutSlowMoRemaining;
        private float _lastTelemetryEmitTimer;
        private bool _baitedDuringCurrentExit;
        private bool _useMetric = true;
        private bool _inputEventsBound;
        private bool _tutorialEnabled;
        private BaitTutorialStage _tutorialStage = BaitTutorialStage.None;
        private int _nextPickupId = 1;

        /// <summary>Gets the current session state.</summary>
        public RaceSessionState State => _state;

        /// <summary>Gets the core Signal Trap event bus.</summary>
        public SignalTrapEventBus EventBus => _eventBus;

        /// <summary>Gets the latest Signal Trap HUD telemetry snapshot.</summary>
        public SignalTrapTelemetry Telemetry => _telemetry;

        /// <summary>Gets player speed in mph.</summary>
        public float SpeedMph => vehicleController != null ? vehicleController.SpeedMph : 0f;

        /// <summary>Gets normalized engine RPM in [0, 1].</summary>
        public float RpmNormalized => vehicleController != null ? vehicleController.RpmNormalized : 0f;

        /// <summary>Gets current forward gear.</summary>
        public int Gear => vehicleController != null ? vehicleController.Gear : 1;

        /// <summary>Gets normalized nitro level in [0, 1].</summary>
        public float Nitro01 => vehicleController != null ? vehicleController.Nitro01 : 0f;

        /// <summary>Gets current vehicle health.</summary>
        public int Health => vehicleController != null ? vehicleController.Health : 0;

        /// <summary>Gets max vehicle health.</summary>
        public int MaxHealth => vehicleController != null ? vehicleController.MaxHealth : 100;

        /// <summary>Gets normalized vehicle health in [0, 1].</summary>
        public float Health01 => vehicleController != null ? vehicleController.Health01 : 0f;

        /// <summary>Gets discrete pursuit heat level (0..3).</summary>
        public int HeatLevel => vehicleController != null ? vehicleController.HeatLevel : 0;

        /// <summary>Gets normalized pursuit heat gauge in [0, 1].</summary>
        public float Heat01 => vehicleController != null ? vehicleController.Heat01 : 0f;

        /// <summary>Gets normalized police bust meter in [0, 1].</summary>
        public float BustProgress01 => _bustProgress01;

        /// <summary>Gets remaining stealth pill immunity seconds.</summary>
        public float StealthRemainingSec => vehicleController != null ? vehicleController.StealthRemainingSec : 0f;

        /// <summary>Gets current 1-based lap number.</summary>
        public int CurrentLap => _currentLap;

        /// <summary>Gets configured total laps.</summary>
        public int TotalLaps => totalLaps;

        /// <summary>Gets current 1-based sector number.</summary>
        public int CurrentSector => _currentSector;

        /// <summary>Gets current run score.</summary>
        public int Score => _score;

        /// <summary>Gets cash earned in the current run.</summary>
        public int CashEarned => _cashEarned;

        /// <summary>Gets near-miss count in the current run.</summary>
        public int NearMissCount => _nearMissCount;

        /// <summary>Gets police takedown count in the current run.</summary>
        public int TakedownCount => _takedownCount;

        /// <summary>Gets count of petty blockers baited.</summary>
        public int BaitedCount => _baitedCount;

        /// <summary>Gets count of exits cleared.</summary>
        public int ExitsCleared => _exitsCleared;

        /// <summary>Gets count of exits missed.</summary>
        public int ExitsMissed => _exitsMissed;

        /// <summary>Gets active racing elapsed time in seconds.</summary>
        public float ElapsedRaceSec => _elapsedRaceSec;

        /// <summary>Gets remaining countdown seconds.</summary>
        public float CountdownRemainingSec => _countdownRemaining;

        /// <summary>Gets whether the session is currently paused.</summary>
        public bool IsPaused => _state == RaceSessionState.Paused;

        /// <summary>Gets whether the player is currently inside a tunnel span.</summary>
        public bool IsInTunnel => roadGenerator != null && roadGenerator.IsInTunnel;

        /// <summary>Gets whether HUD speed units prefer metric km/h.</summary>
        public bool IsUsingMetric => _useMetric;

        /// <summary>Gets the active first-run bait tutorial stage.</summary>
        public BaitTutorialStage TutorialStage => _tutorialStage;

        /// <summary>Gets live read-only snapshot of traffic simulation cars.</summary>
        public IReadOnlyList<TrafficCar> TrafficSnapshot => _trafficPool.CurrentList;

        /// <summary>Gets live read-only snapshot of police interceptors.</summary>
        public IReadOnlyList<PoliceUnit> PoliceSnapshot => _policePool.CurrentList;

        /// <summary>Gets live read-only snapshot of highway pickups.</summary>
        public IReadOnlyList<NitroPickup> PickupsSnapshot => _pickupSnapshot;

        /// <summary>Raised when <see cref="State"/> changes.</summary>
        public event Action<RaceSessionState> StateChanged;

        /// <summary>Raised periodically with refreshed Signal Trap HUD telemetry.</summary>
        public event Action<SignalTrapTelemetry> TelemetryUpdated;

        /// <summary>Raised on countdown seconds (3, 2, 1, 0=GO).</summary>
        public event Action<int> CountdownTick;

        /// <summary>Raised when an exit merge result stamp triggers.</summary>
        public event Action<ExitResultStamp> ExitResultStamped;

        /// <summary>Raised when a petty blocker reaction PIP triggers.</summary>
        public event Action<PettyReactionPip> ReactionPipUpdated;

        /// <summary>Raised on bonus cash popups (cash delta, static label).</summary>
        public event Action<int, string> BonusPopup;

        /// <summary>Raised when the first-run bait tutorial stage advances.</summary>
        public event Action<BaitTutorialStage> BaitTutorialStageChanged;

        /// <summary>Raised when a race ends (finished, wrecked, or busted).</summary>
        public event Action<RaceSessionResult> SessionEnded;

        private void Awake()
        {
            _onTrafficVaultOver = HandleTrafficVaultOver;
            _onTrafficEngaged = HandleTrafficEngaged;
            _onTrafficBaited = HandleTrafficBaited;
            _onTrafficCollision = HandleTrafficCollision;
            _onTrafficNearMiss = HandleTrafficNearMiss;
            _onPoliceTakedown = HandlePoliceTakedown;
            _onPoliceImpact = HandlePoliceImpact;
            _onPoliceEvadedAll = HandlePoliceEvadedAll;

            AutoWireReferences();
            BindInputEvents();

            if (fmodVehicleAudio != null && fallbackAudio != null)
            {
                fmodVehicleAudio.SetFallback(fallbackAudio);
            }
            if (fmodAmbienceBridge != null && fallbackAudio != null)
            {
                fmodAmbienceBridge.SetFallback(fallbackAudio);
            }
        }

        private void Start()
        {
            if (autoStartOnAwake)
            {
                StartRace(defaultTrack, defaultBiome, defaultVehicle, defaultDifficulty, enableBaitTutorialByDefault);
            }
        }

        private void OnEnable()
        {
            BindInputEvents();
            if (vehicleController != null)
            {
                vehicleController.Wrecked += HandlePlayerWrecked;
            }
            if (roadGenerator != null)
            {
                roadGenerator.TunnelStateChanged += HandleTunnelStateChanged;
            }
        }

        private void OnDisable()
        {
            UnbindInputEvents();
            if (vehicleController != null)
            {
                vehicleController.Wrecked -= HandlePlayerWrecked;
            }
            if (roadGenerator != null)
            {
                roadGenerator.TunnelStateChanged -= HandleTunnelStateChanged;
            }
            RestoreTimeScale();
        }

        private void OnDestroy()
        {
            RestoreTimeScale();
        }

        private void Update()
        {
            if (_state == RaceSessionState.Racing || _state == RaceSessionState.Countdown)
            {
                float unscaledDt = Time.unscaledDeltaTime;
                if (unscaledDt > 0.0001f)
                {
                    _fpsSampleAccum += 1f / unscaledDt;
                    _fpsSampleFrames++;
                }

                if (_fakeOutSlowMoRemaining > 0f)
                {
                    _fakeOutSlowMoRemaining -= unscaledDt;
                    if (_fakeOutSlowMoRemaining <= 0f)
                    {
                        _fakeOutSlowMoRemaining = 0f;
                        RestoreTimeScale();
                    }
                }
            }
        }

        private void FixedUpdate()
        {
            float dt = Mathf.Min(Time.fixedDeltaTime, HighwayConstants.MaxClampDt);
            float unscaledDt = Mathf.Min(Time.fixedUnscaledDeltaTime, HighwayConstants.MaxClampDt);

            switch (_state)
            {
                case RaceSessionState.Countdown:
                    StepCountdown(unscaledDt);
                    break;

                case RaceSessionState.Racing:
                    StepRacing(dt);
                    break;

                case RaceSessionState.WreckedSlowMo:
                    StepEndSlowMo(unscaledDt, RaceSessionState.Wrecked, "WRECKED");
                    break;

                case RaceSessionState.BustedSlowMo:
                    StepEndSlowMo(unscaledDt, RaceSessionState.Busted, "BUSTED");
                    break;
            }
        }

        /// <summary>Sets HUD unit display preference (metric km/h vs imperial mph).</summary>
        public void SetUseMetric(bool useMetric)
        {
            _useMetric = useMetric;
        }

        /// <summary>Enables or disables the first-run rigged bait tutorial flow.</summary>
        public void SetBaitTutorialEnabled(bool enabled)
        {
            _tutorialEnabled = enabled;
        }

        /// <summary>Starts a race session using ScriptableObject definitions.</summary>
        public void StartRace(
            BiomeTrackDef track = null,
            BiomeDef biome = null,
            VehicleDef vehicle = null,
            RashDifficulty difficulty = RashDifficulty.Street,
            bool enableBaitTutorial = false)
        {
            _activeTrack = track != null ? track : defaultTrack;
            _activeBiome = biome != null ? biome : defaultBiome;
            _activeVehicle = vehicle != null ? vehicle : defaultVehicle;
            _activeDifficulty = difficulty;
            _tutorialEnabled = enableBaitTutorial;

            _activeTrackDto = _activeTrack != null
                ? _activeTrack.ToDto()
                : BuildDefaultTrackDto();

            if (_activeBiome != null)
            {
                _activeBiomeId = _activeBiome.id;
            }
            else if (!string.IsNullOrEmpty(_activeTrackDto.biomeId))
            {
                _activeBiomeId = _activeTrackDto.biomeId;
            }
            else
            {
                _activeBiomeId = "coastal_highway";
            }

            _diffStats = _activeDifficulty.GetStats();
            InitializeRunState();
        }

        /// <summary>Restarts the active race with the same track, biome, vehicle, and difficulty.</summary>
        public void RestartSession()
        {
            StartRace(_activeTrack, _activeBiome, _activeVehicle, _activeDifficulty, false);
        }

        /// <summary>Pauses gameplay and restores normal time scale for crisp menus.</summary>
        public void PauseSession()
        {
            if (_state != RaceSessionState.Racing && _state != RaceSessionState.Countdown) return;
            _stateBeforePause = _state;
            Time.timeScale = 0f;
            SetState(RaceSessionState.Paused);
        }

        /// <summary>Resumes gameplay from pause.</summary>
        public void ResumeSession()
        {
            if (_state != RaceSessionState.Paused) return;
            Time.timeScale = _fakeOutSlowMoRemaining > 0f ? FakeOutSlowMoScale : 1f;
            SetState(_stateBeforePause);
        }

        /// <summary>Toggles pause/resume state.</summary>
        public void TogglePause()
        {
            if (_state == RaceSessionState.Paused) ResumeSession();
            else PauseSession();
        }

        private void InitializeRunState()
        {
            RestoreTimeScale();
            _fakeOutSlowMoRemaining = 0f;
            _slowMoTimer = 0f;
            _bustProgress01 = 0f;
            _blinkTimer = 0f;
            _blinkOn = false;
            _exitSeq = 0;
            _currentLap = 1;
            _currentSector = 1;
            _score = 0;
            _cashEarned = 0;
            _nearMissCount = 0;
            _takedownCount = 0;
            _baitedCount = 0;
            _exitsCleared = 0;
            _exitsMissed = 0;
            _activeBlockerCount = 0;
            _elapsedRaceSec = 0f;
            _fpsSampleAccum = 0f;
            _fpsSampleFrames = 0;
            _prevPlayerZ = 0f;
            _activePip = null;
            _activeExitStamp = null;
            _baitedDuringCurrentExit = false;
            _lastTelemetryEmitTimer = 0f;
            _countdownRemaining = CountdownDurationSec;
            _lastCountdownWholeSec = -1;

            for (int i = 0; i < _prevTrafficIds.Length; i++)
            {
                _prevTrafficIds[i] = -1;
                _prevTrafficDz[i] = 0f;
            }

            if (inputController != null)
            {
                inputController.ResetInputState();
            }

            if (vehicleController != null)
            {
                vehicleController.SetExternalSimulation(true);
                if (_activeVehicle != null)
                {
                    vehicleController.ApplyVehicleDef(_activeVehicle);
                }
                float startX = _activeTrackDto.isLeftHandTraffic
                    ? HighwayConstants.LaneCentersNorm[1]
                    : HighwayConstants.LaneCentersNorm[2];
                vehicleController.ResetVehicle(startX, 0f, 38f);
                vehicleController.SetEnvironmentParams(
                    _activeTrackDto.gripMult > 0f ? _activeTrackDto.gripMult : 1f,
                    _activeBiome != null ? _activeBiome.wetness : 0f,
                    _diffStats.CopHeatMult);
                if (cameraRig != null)
                {
                    cameraRig.SetTarget(vehicleController.transform, vehicleController);
                }
            }

            if (roadGenerator != null)
            {
                roadGenerator.InitializePool();
                if (_activeBiome != null)
                {
                    roadGenerator.ConfigureForBiome(_activeTrack, _activeBiome);
                }
            }

            if (weatherController != null && _activeBiome != null)
            {
                weatherController.ApplyBiome(_activeBiome.ToDto());
            }

            if (fmodAmbienceBridge != null)
            {
                RashWeather weather = _activeBiome != null ? _activeBiome.weatherType : RashWeather.Clear;
                fmodAmbienceBridge.ConfigureBiome(_activeBiomeId, weather);
            }

            _trafficPool.ResetForRace(_activeTrackDto, _activeDifficulty);
            _policePool.ResetForRace();
            ResetPickups(0f);

            _activeExit = SignalTrapAiEngine.BuildNextExit(
                currentZ: 0f,
                trackLength: _activeTrackDto.lengthMeters,
                isLeftHandTraffic: _activeTrackDto.isLeftHandTraffic,
                sequenceIdx: _exitSeq++,
                config: _trapConfig,
                rng: _exitRng);

            if (roadGenerator != null) roadGenerator.UpdateRoad(0f, _activeExit);
            if (trafficViewPool != null)
            {
                bool isNight = _activeBiome != null && _activeBiome.isNight;
                trafficViewPool.SyncViews(_trafficPool.CurrentList, 0f, false, isNight);
            }
            if (policeViewPool != null) policeViewPool.HideAll();

            _tutorialStage = _tutorialEnabled ? BaitTutorialStage.PromptSignal : BaitTutorialStage.None;
            if (_tutorialEnabled)
            {
                BaitTutorialStageChanged?.Invoke(_tutorialStage);
            }

            RefreshTelemetryStruct(SignalDirection.None, string.Empty);
            SetState(RaceSessionState.Countdown);
        }

        private void StepCountdown(float unscaledDt)
        {
            _countdownRemaining -= unscaledDt;
            int wholeSec = Mathf.Max(0, Mathf.CeilToInt(_countdownRemaining));
            if (wholeSec != _lastCountdownWholeSec)
            {
                _lastCountdownWholeSec = wholeSec;
                bool isGo = wholeSec == 0;
                CountdownTick?.Invoke(wholeSec);
                if (fmodVehicleAudio != null) fmodVehicleAudio.PlayCountdown(isGo);
                else if (fallbackAudio != null) fallbackAudio.PlayCountdown(isGo);
            }

            if (_countdownRemaining <= 0f)
            {
                _countdownRemaining = 0f;
                SetState(RaceSessionState.Racing);
            }
        }

        private void StepRacing(float dt)
        {
            _elapsedRaceSec += dt;

            PlayerInputSnapshot input = inputController != null
                ? inputController.CurrentSnapshot
                : new PlayerInputSnapshot(0f, 1f, false, false, false, false, SignalDirection.None, false, false, false, false, false, false);

            // Blinker relay cadence
            bool hasSignal = input.ActiveSignal != SignalDirection.None;
            if (hasSignal)
            {
                _blinkTimer += dt;
                if (_blinkTimer >= BlinkCycleIntervalSec)
                {
                    _blinkTimer -= BlinkCycleIntervalSec;
                    _blinkOn = !_blinkOn;
                    if (fmodVehicleAudio != null) fmodVehicleAudio.PlayBlinkerClick(_blinkOn);
                    else if (fallbackAudio != null) fallbackAudio.PlayBlinkerClick(_blinkOn);
                }
            }
            else
            {
                _blinkTimer = 0f;
                _blinkOn = false;
            }

            // Lock closest adjacent blocker immediately when toggling blinker beside traffic
            float playerX = vehicleController != null ? vehicleController.NormX : 0f;
            float playerZ = vehicleController != null ? vehicleController.WorldZ : 0f;
            float playerSpeed = vehicleController != null ? vehicleController.SpeedMph : 0f;

            if (input.SignalJustToggled && input.ActiveSignal != SignalDirection.None)
            {
                _trafficPool.LockClosestAdjacentBlockerNow(
                    playerX, playerZ, playerSpeed, input.ActiveSignal, _onTrafficEngaged);
                _eventBus.Emit(new TurnSignalToggledEvent(input.ActiveSignal, true));
                AdvanceTutorial(BaitTutorialStage.PromptFakeOut);
            }
            else if (input.SignalJustCancelled)
            {
                _eventBus.Emit(new TurnSignalToggledEvent(SignalDirection.None, false));
            }

            // Advance vehicle physics
            _prevPlayerZ = playerZ;
            if (vehicleController != null)
            {
                bool cockpit = cameraRig != null && cameraRig.IsCockpitOrDashcam;
                vehicleController.SetBlinkerVisual(input.ActiveSignal, _blinkOn);
                vehicleController.SetAudioContext(cockpit, IsInTunnel);
                vehicleController.StepPhysics(input, dt, _activeExit);
                playerX = vehicleController.NormX;
                playerZ = vehicleController.WorldZ;
                playerSpeed = vehicleController.SpeedMph;
            }

            // Road segments, expansion joints, tunnel & lap checks
            if (roadGenerator != null)
            {
                roadGenerator.UpdateRoad(playerZ, _activeExit);
                if (roadGenerator.DidCrossExpansionJoint(_prevPlayerZ, playerZ, out _))
                {
                    if (cameraRig != null)
                    {
                        float bumpIntensity = Mathf.Clamp(playerSpeed / 110f, 0.25f, 1.1f);
                        cameraRig.TriggerExpansionJointBump(bumpIntensity);
                    }
                }

                _currentLap = roadGenerator.GetCurrentLap(playerZ);
                _currentSector = roadGenerator.GetCurrentSector(playerZ);
                if (roadGenerator.DidCrossStartFinish(_prevPlayerZ, playerZ, out int completedLap) && completedLap >= totalLaps)
                {
                    FinishRace(true, "RACE COMPLETE");
                    return;
                }
            }

            // Step traffic pool & Signal Trap AI
            bool signalCancelled = input.SignalJustCancelled || input.FakeSignalDoublePump;
            bool braking = vehicleController != null && vehicleController.IsBraking;
            float playerY = vehicleController != null ? vehicleController.WorldY : 0f;

            _activeBlockerCount = _trafficPool.StepAll(
                dt: dt,
                playerX: playerX,
                playerZ: playerZ,
                playerSpeedMph: playerSpeed,
                playerBraking: braking,
                playerSignal: input.ActiveSignal,
                signalJustCancelled: signalCancelled,
                track: _activeTrackDto,
                config: _trapConfig,
                exitObjective: _activeExit,
                playerY: playerY,
                onVaultOver: _onTrafficVaultOver,
                onEngaged: _onTrafficEngaged,
                onBaited: _onTrafficBaited,
                onCollision: _onTrafficCollision,
                onNearMiss: _onTrafficNearMiss);

            // Detect Doppler pass-bys
            DetectTrafficPassBys(playerX, playerZ, playerSpeed);

            // Step police interceptors & bust meter
            int heatLevel = vehicleController != null ? vehicleController.HeatLevel : 0;
            bool nitroActive = vehicleController != null && vehicleController.IsNitroActive;
            float latVelNorm = vehicleController != null ? vehicleController.LateralVelocityNorm : 0f;

            (bool anyWithinCapture, float closestDistM) = _policePool.StepAll(
                dt: dt,
                heatLevel: heatLevel,
                playerX: playerX,
                playerZ: playerZ,
                playerSpeedMph: playerSpeed,
                playerNitro: nitroActive,
                playerLateralVel: latVelNorm,
                onTakedown: _onPoliceTakedown,
                onPlayerImpact: _onPoliceImpact,
                onEvadedAll: _onPoliceEvadedAll);

            StepBustTimer(dt, anyWithinCapture, closestDistM, playerSpeed, heatLevel);

            // Step pickups
            StepPickups(playerX, playerZ);

            // Step exit objective milestones & merge grading
            StepExitObjective(playerX, playerZ);

            // Sync visual pools
            bool isNight = _activeBiome != null && _activeBiome.isNight;
            if (trafficViewPool != null)
            {
                trafficViewPool.SyncViews(_trafficPool.CurrentList, playerZ, _blinkOn, isNight);
            }
            if (policeViewPool != null)
            {
                policeViewPool.SyncViews(_policePool.CurrentList, playerX, playerZ, false);
            }

            // Update weather & ambience
            float wetness = _activeBiome != null ? _activeBiome.wetness : 0f;
            if (weatherController != null)
            {
                weatherController.SetPlayerSpeedMph(playerSpeed);
                weatherController.SetInTunnel(IsInTunnel);
            }
            if (fmodAmbienceBridge != null)
            {
                bool cockpit = cameraRig != null && cameraRig.IsCockpitOrDashcam;
                fmodAmbienceBridge.UpdateEnvironment(playerSpeed, wetness, cockpit, IsInTunnel);
                bool sirenActive = heatLevel > 0 && policeViewPool != null && policeViewPool.AnyActivePursuer;
                float sirenDist = policeViewPool != null ? policeViewPool.ClosestPursuerDistanceM : closestDistM;
                fmodAmbienceBridge.UpdatePoliceSiren(sirenActive, sirenDist, heatLevel);
            }

            // Decay reaction PIP & exit stamp timers
            StepTransientHudTimers(dt);

            // Periodic telemetry emission (zero-GC struct)
            _lastTelemetryEmitTimer += dt;
            if (_lastTelemetryEmitTimer >= TelemetryEmitIntervalSec)
            {
                _lastTelemetryEmitTimer = 0f;
                RefreshTelemetryStruct(input.ActiveSignal, _telemetry.LastSideCue);
                TelemetryUpdated?.Invoke(_telemetry);
            }
        }

        private void StepBustTimer(float dt, bool anyWithinCapture, float closestDistM, float playerSpeedMph, int heatLevel)
        {
            if (heatLevel <= 0)
            {
                _bustProgress01 = Mathf.Max(0f, _bustProgress01 - dt / HighwayConstants.PoliceBustDrainSec);
                return;
            }

            if (anyWithinCapture && playerSpeedMph < HighwayConstants.PoliceBustSpeedThresholdMph)
            {
                _bustProgress01 = Mathf.Clamp01(_bustProgress01 + dt / HighwayConstants.PoliceBustFillSec);
                if (_bustProgress01 >= 1f)
                {
                    _slowMoTimer = HighwayConstants.BustedSlowmoSec;
                    Time.timeScale = 0.30f;
                    SetState(RaceSessionState.BustedSlowMo);
                }
            }
            else if (closestDistM >= HighwayConstants.PoliceBustEscapeM || playerSpeedMph >= HighwayConstants.PoliceEscapeSpeedMph)
            {
                _bustProgress01 = Mathf.Max(0f, _bustProgress01 - dt / HighwayConstants.PoliceBustDrainSec);
            }
        }

        private void StepEndSlowMo(float unscaledDt, RaceSessionState endState, string reason)
        {
            _slowMoTimer -= unscaledDt;
            if (_slowMoTimer <= 0f)
            {
                RestoreTimeScale();
                FinishRace(false, reason, endState);
            }
        }

        private void StepExitObjective(float playerX, float playerZ)
        {
            if (!_activeExit.HasValue) return;
            ExitObjective exit = _activeExit.Value;
            float distM = exit.ExitZ - playerZ;

            int milestone = distM <= 60f ? 60 : (distM <= 120f ? 120 : (distM <= 250f ? 250 : 9999));
            if (milestone < exit.LastAnnouncedMilestoneM && distM > 0f)
            {
                exit = exit.WithLastAnnouncedMilestone(milestone);
                _activeExit = exit;
                _eventBus.Emit(new ExitApproachingEvent(distM, exit.ExitLaneIndex, exit.ExitName, exit.IsRightSide));
            }

            if (playerZ >= exit.ExitZ)
            {
                bool inExitLane = exit.IsRightSide ? playerX >= 0.42f : playerX <= -0.42f;
                MergeQuality quality;
                if (!inExitLane)
                {
                    quality = MergeQuality.MissedExit;
                    _exitsMissed++;
                }
                else if (_baitedDuringCurrentExit)
                {
                    quality = MergeQuality.BaitedEscape;
                    _exitsCleared++;
                }
                else if (_activeBlockerCount > 0)
                {
                    quality = MergeQuality.AggressiveCut;
                    _exitsCleared++;
                }
                else
                {
                    quality = MergeQuality.CleanMerge;
                    _exitsCleared++;
                }

                int cashDelta = Mathf.RoundToInt(quality.BonusCash() * _diffStats.PayoutMult);
                _cashEarned = Mathf.Max(0, _cashEarned + cashDelta);
                if (cashDelta > 0) _score += cashDelta;

                bool success = quality != MergeQuality.MissedExit;
                if (fmodVehicleAudio != null) fmodVehicleAudio.PlayChime(success);
                else if (fallbackAudio != null)
                {
                    if (success) fallbackAudio.PlayPositiveChime();
                    else fallbackAudio.PlayNegativeChime();
                }

                _eventBus.Emit(new ExitResultEvent(success, quality, exit.ExitName, cashDelta));
                _activeExitStamp = new ExitResultStamp(quality, exit.ExitName, cashDelta, ExitStampDurationSec);
                ExitResultStamped?.Invoke(_activeExitStamp.Value);

                if (success)
                {
                    AdvanceTutorial(BaitTutorialStage.Completed);
                }

                if (inputController != null)
                {
                    inputController.SetActiveSignalSilent(SignalDirection.None);
                }

                _baitedDuringCurrentExit = false;
                _activeExit = SignalTrapAiEngine.BuildNextExit(
                    currentZ: playerZ,
                    trackLength: _activeTrackDto.lengthMeters,
                    isLeftHandTraffic: _activeTrackDto.isLeftHandTraffic,
                    sequenceIdx: _exitSeq++,
                    config: _trapConfig,
                    rng: _exitRng);
            }
        }

        private void ResetPickups(float startZ)
        {
            _pickupSnapshot.Clear();
            for (int i = 0; i < _pickups.Length; i++)
            {
                PickupKind kind = (i % 3) switch
                {
                    0 => PickupKind.Nitro,
                    1 => PickupKind.Health,
                    _ => PickupKind.LosePolice
                };
                float laneX = HighwayConstants.LaneCentersNorm[i % HighwayConstants.LaneCentersNorm.Length];
                float z = startZ + 140f + i * 165f;
                _pickups[i] = new NitroPickup(_nextPickupId++, laneX, z, RouteBranch.Main, HighwayConstants.NitroPickupRefill, false, kind);
                _pickupSnapshot.Add(_pickups[i]);
            }
        }

        private void StepPickups(float playerX, float playerZ)
        {
            _pickupSnapshot.Clear();
            for (int i = 0; i < _pickups.Length; i++)
            {
                NitroPickup p = _pickups[i];
                float dz = p.Z - playerZ;
                if (dz < -18f || p.Collected)
                {
                    PickupKind nextKind = (PickupKind)((i + _nextPickupId) % 3);
                    float nextLane = HighwayConstants.LaneCentersNorm[_pickupRng.Next(HighwayConstants.LaneCentersNorm.Length)];
                    float nextZ = playerZ + 220f + (float)_pickupRng.NextDouble() * 340f;
                    p = new NitroPickup(_nextPickupId++, nextLane, nextZ, RouteBranch.Main, HighwayConstants.NitroPickupRefill, false, nextKind);
                }
                else if (Mathf.Abs(dz) < 3.4f && Mathf.Abs(p.X - playerX) < 0.28f)
                {
                    p = p.WithCollected(true);
                    ApplyPickupEffect(p);
                }
                _pickups[i] = p;
                _pickupSnapshot.Add(p);
            }
        }

        private void ApplyPickupEffect(NitroPickup pickup)
        {
            if (vehicleController == null) return;
            switch (pickup.Kind)
            {
                case PickupKind.Nitro:
                    vehicleController.RefillNitro(pickup.FuelValue);
                    BonusPopup?.Invoke(50, LabelNitro);
                    break;
                case PickupKind.Health:
                    vehicleController.RepairFraction(pickup.HealFraction);
                    BonusPopup?.Invoke(50, LabelRepair);
                    break;
                case PickupKind.LosePolice:
                    vehicleController.ApplyStealthGrace(HighwayConstants.StealthPillGraceSec);
                    _policePool.EvadeActiveUnits();
                    BonusPopup?.Invoke(100, LabelStealth);
                    break;
            }
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayChime(true);
            else if (fallbackAudio != null) fallbackAudio.PlayPositiveChime();
        }

        private void DetectTrafficPassBys(float playerX, float playerZ, float playerSpeedMph)
        {
            IReadOnlyList<TrafficCar> cars = _trafficPool.CurrentList;
            int count = Mathf.Min(cars.Count, _prevTrafficIds.Length);
            for (int i = 0; i < count; i++)
            {
                TrafficCar car = cars[i];
                float dz = car.Z - playerZ;
                if (_prevTrafficIds[i] == car.Id && _prevTrafficDz[i] > 0f && dz <= 0f)
                {
                    float relSpeed = Mathf.Abs(playerSpeedMph - car.Speed);
                    if (relSpeed > 18f)
                    {
                        float pan = Mathf.Clamp((car.X - playerX) * 1.4f, -0.95f, 0.95f);
                        bool isTruck = car.Kind == TrafficKind.HeavyTruck;
                        if (fmodAmbienceBridge != null) fmodAmbienceBridge.TriggerPassBy(relSpeed, pan, isTruck);
                        else if (fallbackAudio != null) fallbackAudio.PlayPassBy(relSpeed, pan);
                    }
                }
                _prevTrafficIds[i] = car.Id;
                _prevTrafficDz[i] = dz;
            }
        }

        private void StepTransientHudTimers(float dt)
        {
            if (_activePip.HasValue)
            {
                PettyReactionPip pip = _activePip.Value;
                float rem = pip.RemainingSec - dt;
                _activePip = rem > 0f
                    ? new PettyReactionPip(pip.AiVehicleId, pip.DriverLine, pip.IsBaited, rem, pip.MaxSec, pip.CarColor, pip.Kind)
                    : (PettyReactionPip?)null;
            }

            if (_activeExitStamp.HasValue)
            {
                ExitResultStamp stamp = _activeExitStamp.Value;
                float rem = stamp.RemainingSec - dt;
                _activeExitStamp = rem > 0f
                    ? new ExitResultStamp(stamp.Quality, stamp.ExitName, stamp.CashDelta, rem)
                    : (ExitResultStamp?)null;
            }
        }

        private void RefreshTelemetryStruct(SignalDirection activeSignal, string sideCue)
        {
            float playerZ = vehicleController != null ? vehicleController.WorldZ : 0f;
            int exitDistM = _activeExit.HasValue ? Mathf.Max(0, Mathf.RoundToInt(_activeExit.Value.ExitZ - playerZ)) : 0;

            _telemetry = new SignalTrapTelemetry
            {
                ActiveSignal = activeSignal,
                SignalBlinkOn = _blinkOn,
                ExitObjective = _activeExit,
                ExitDistanceM = exitDistM,
                ActiveBlockerCount = _activeBlockerCount,
                BaitedCount = _baitedCount,
                ExitsCleared = _exitsCleared,
                ExitsMissed = _exitsMissed,
                ReactionPip = _activePip,
                ExitStamp = _activeExitStamp,
                LastSideCue = sideCue ?? string.Empty
            };
        }

        private void HandleTrafficVaultOver(TrafficCar car)
        {
            int bonus = 120;
            _cashEarned += bonus;
            _score += bonus * 2;
            BonusPopup?.Invoke(bonus, LabelVaultOver);
        }

        private void HandleTrafficEngaged(TrafficCar car)
        {
            float playerX = vehicleController != null ? vehicleController.NormX : 0f;
            string cue = car.X < playerX ? CueBlockerLeft : CueBlockerRight;
            string line = SignalTrapAiEngine.PickBlockLine(car.Id, car.IsRival);
            _activePip = new PettyReactionPip(car.Id, line, false, ReactionPipDurationSec, ReactionPipDurationSec, car.Color, car.Kind);
            _telemetry.LastSideCue = cue;
            _eventBus.Emit(new PettyBlockEngagedEvent(car.Id, car.Color, car.Kind, false));
            ReactionPipUpdated?.Invoke(_activePip.Value);
            AdvanceTutorial(BaitTutorialStage.PromptFakeOut);
        }

        private void HandleTrafficBaited(TrafficCar car)
        {
            _baitedCount++;
            _baitedDuringCurrentExit = true;
            int bonus = 150;
            _cashEarned += bonus;
            _score += 250;
            string line = SignalTrapAiEngine.PickBaitLine(car.Id);
            _activePip = new PettyReactionPip(car.Id, line, true, ReactionPipDurationSec, ReactionPipDurationSec, car.Color, car.Kind);
            _telemetry.LastSideCue = CueBaited;
            _eventBus.Emit(new PettyBlockEngagedEvent(car.Id, car.Color, car.Kind, true));
            ReactionPipUpdated?.Invoke(_activePip.Value);

            if (cameraRig != null)
            {
                SignalDirection dir = inputController != null ? inputController.ActiveSignal : SignalDirection.Right;
                cameraRig.TriggerFakeOutWhip(dir);
                if (!cameraRig.IsComfortModeEffective && _state == RaceSessionState.Racing)
                {
                    _fakeOutSlowMoRemaining = FakeOutSlowMoSec;
                    Time.timeScale = FakeOutSlowMoScale;
                }
            }

            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayChime(true);
            else if (fallbackAudio != null) fallbackAudio.PlayPositiveChime();

            AdvanceTutorial(BaitTutorialStage.PromptExit);
        }

        private void HandleTrafficCollision(TrafficCar car, float pushSide)
        {
            float baseDmg = car.Kind == TrafficKind.HeavyTruck ? 14f : HighwayConstants.SideSwipeSelfDamageMax * 2.5f;
            int dmg = Mathf.Max(1, Mathf.RoundToInt(baseDmg * _diffStats.DamageMult));
            if (vehicleController != null)
            {
                vehicleController.ApplyDamage(dmg);
                vehicleController.ApplyLateralImpulse(pushSide, 4.8f, 14f);
            }
            float playerX = vehicleController != null ? vehicleController.NormX : 0f;
            float pan = Mathf.Clamp((car.X - playerX) * 1.4f, -0.95f, 0.95f);
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayImpact(0.75f, pan);
            else if (fallbackAudio != null) fallbackAudio.PlayImpact(0.75f, pan);

            if (cameraRig != null) cameraRig.TriggerImpactShake(0.75f);
            _eventBus.Emit(new VehicleCollisionEvent(car.X, car.Z, 0.75f, vehicleController != null && vehicleController.IsWrecked));
        }

        private void HandleTrafficNearMiss(TrafficCar car)
        {
            _nearMissCount++;
            int bonus = 75;
            _cashEarned += bonus;
            _score += 125;
            BonusPopup?.Invoke(bonus, LabelNearMiss);

            if (cameraRig != null && vehicleController != null)
            {
                float sideSign = car.X >= vehicleController.NormX ? 1f : -1f;
                cameraRig.TriggerNearMissBuffet(sideSign, vehicleController.SpeedMph);
            }
        }

        private void HandlePoliceTakedown(PoliceUnit unit)
        {
            _takedownCount++;
            int bonus = HighwayConstants.PoliceTakedownBonusCash;
            _cashEarned += bonus;
            _score += 600;
            BonusPopup?.Invoke(bonus, LabelTakedown);
            if (cameraRig != null) cameraRig.TriggerImpactShake(0.9f);
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayImpact(0.95f, 0f);
            else if (fallbackAudio != null) fallbackAudio.PlayImpact(0.95f, 0f);
        }

        private void HandlePoliceImpact(PoliceUnit unit, int selfDmg, float pushSide)
        {
            if (vehicleController != null)
            {
                int dmg = Mathf.Max(0, Mathf.RoundToInt(selfDmg * _diffStats.DamageMult));
                vehicleController.ApplyDamage(dmg);
                vehicleController.ApplyLateralImpulse(pushSide, 5.2f, 10f);
            }
            if (cameraRig != null) cameraRig.TriggerImpactShake(0.65f);
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayImpact(0.65f, 0f);
            else if (fallbackAudio != null) fallbackAudio.PlayImpact(0.65f, 0f);
        }

        private void HandlePoliceEvadedAll()
        {
            int bonus = HighwayConstants.PoliceEvadedBonusCash;
            _cashEarned += bonus;
            _score += 350;
            BonusPopup?.Invoke(bonus, LabelEvaded);
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayChime(true);
            else if (fallbackAudio != null) fallbackAudio.PlayPositiveChime();
        }

        private void HandlePlayerWrecked()
        {
            if (_state != RaceSessionState.Racing) return;
            _slowMoTimer = HighwayConstants.WreckedSlowmoSec;
            Time.timeScale = 0.28f;
            SetState(RaceSessionState.WreckedSlowMo);
        }

        private void HandleTunnelStateChanged(bool inTunnel)
        {
            if (weatherController != null) weatherController.SetInTunnel(inTunnel);
        }

        private void HandleCameraCycleRequested()
        {
            if (cameraRig != null) cameraRig.CyclePreset();
        }

        private void HandlePauseRequested()
        {
            TogglePause();
        }

        private void HandleHornTriggered()
        {
            if (fallbackAudio != null) fallbackAudio.PlayHorn();
        }

        private void AdvanceTutorial(BaitTutorialStage target)
        {
            if (!_tutorialEnabled || _tutorialStage == BaitTutorialStage.None || _tutorialStage >= target) return;
            _tutorialStage = target;
            BaitTutorialStageChanged?.Invoke(_tutorialStage);
        }

        private void FinishRace(bool victory, string reason, RaceSessionState endState = RaceSessionState.Finished)
        {
            RestoreTimeScale();
            int prize = victory
                ? ProgressionEconomy.ComputeRacePrize(ProgressionEconomy.EffectivePrize(_activeTrackDto.rewardFirst), _activeDifficulty)
                : 0;
            _cashEarned += prize;
            _score += prize;
            float avgFps = _fpsSampleFrames > 0 ? _fpsSampleAccum / _fpsSampleFrames : 60f;
            int ratingDelta = victory ? (25 + _exitsCleared * 5 + _baitedCount * 3) : -10;

            SetState(endState);
            var result = new RaceSessionResult(
                victory: victory,
                endReason: reason,
                biomeId: _activeBiomeId,
                cashEarned: _cashEarned,
                score: _score,
                baitedCount: _baitedCount,
                exitsCleared: _exitsCleared,
                exitsMissed: _exitsMissed,
                takedownCount: _takedownCount,
                nearMissCount: _nearMissCount,
                elapsedSec: _elapsedRaceSec,
                avgFps: avgFps,
                ratingDelta: ratingDelta);
            SessionEnded?.Invoke(result);
        }

        private void SetState(RaceSessionState next)
        {
            if (_state == next) return;
            _state = next;
            StateChanged?.Invoke(_state);
        }

        private void BindInputEvents()
        {
            if (_inputEventsBound || inputController == null) return;
            _inputEventsBound = true;
            inputController.CameraCycleRequested += HandleCameraCycleRequested;
            inputController.PauseRequested += HandlePauseRequested;
            inputController.HornTriggered += HandleHornTriggered;
        }

        private void UnbindInputEvents()
        {
            if (!_inputEventsBound || inputController == null) return;
            _inputEventsBound = false;
            inputController.CameraCycleRequested -= HandleCameraCycleRequested;
            inputController.PauseRequested -= HandlePauseRequested;
            inputController.HornTriggered -= HandleHornTriggered;
        }

        private void AutoWireReferences()
        {
            if (inputController == null) inputController = FindFirstObjectByType<PlayerInputController>();
            if (vehicleController == null) vehicleController = FindFirstObjectByType<VehicleController>();
            if (roadGenerator == null) roadGenerator = FindFirstObjectByType<RoadSplineGenerator>();
            if (trafficViewPool == null) trafficViewPool = FindFirstObjectByType<TrafficViewPool>();
            if (policeViewPool == null) policeViewPool = FindFirstObjectByType<PoliceViewPool>();
            if (cameraRig == null) cameraRig = FindFirstObjectByType<LiveViewCameraRig>();
            if (weatherController == null) weatherController = FindFirstObjectByType<WeatherController>();
            if (fmodVehicleAudio == null) fmodVehicleAudio = FindFirstObjectByType<FmodVehicleAudio>();
            if (fmodAmbienceBridge == null) fmodAmbienceBridge = FindFirstObjectByType<FmodAmbienceBridge>();
            if (fallbackAudio == null) fallbackAudio = FindFirstObjectByType<ProceduralFallbackAudio>();
        }

        private static TrackDefDto BuildDefaultTrackDto()
        {
            return new TrackDefDto
            {
                index = 0,
                name = "PACIFIC COAST",
                lengthMeters = HighwayConstants.LapLengthM * HighwayConstants.DefaultTotalLaps,
                rewardFirst = 1000,
                gripMult = 1.0f,
                biomeId = "coastal_highway",
                isLeftHandTraffic = false
            };
        }

        private static void RestoreTimeScale()
        {
            if (Mathf.Abs(Time.timeScale - 1f) > 0.001f)
            {
                Time.timeScale = 1f;
            }
        }
    }
}
