using System;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Rendering;
using SignalTrap.Services;
using UnityEngine;
using UnityEngine.SceneManagement;

namespace SignalTrap.Gameplay
{
    public enum GameFlowState
    {
        Boot,
        WarmingShaders,
        Menu,
        Garage,
        LoadingRace,
        Race,
        Results
    }

    /// <summary>
    /// Persistent top-level game flow &amp; service composition root:
    /// Boot -&gt; <see cref="ShaderWarmupRunner"/> -&gt; Menu / Garage / Race scene transitions
    /// via <see cref="AddressablesBiomeLoader"/>, wiring persistence, economy, billing, mediation,
    /// telemetry, cloud leaderboards, and graphics tier management.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class GameFlowController : MonoBehaviour
    {
        [Header("Scene Flow")]
        [SerializeField] private bool persistAcrossScenes = true;
        [SerializeField] private bool autoBootOnStart = true;
        [SerializeField] private bool loadScenesOnTransition = true;
        [SerializeField] private string menuSceneName = "Menu";
        [SerializeField] private string garageSceneName = "Garage";
        [SerializeField] private string defaultRaceBiomeId = "coastal_highway";

        [Header("Service Config")]
        [SerializeField] private string rewardedAdUnitId = "";
        [SerializeField] private string leaderboardId = "signal_trap_high_score";
        [SerializeField] private string cloudSaveSlotName = "signal_trap_main_save";
        [SerializeField] private bool autoSignInCloud = true;

        [Header("Catalog References (Optional)")]
        [SerializeField] private BiomeDef[] biomes;
        [SerializeField] private BiomeTrackDef[] tracks;
        [SerializeField] private VehicleDef[] vehicles;
        [SerializeField] private EconomyCatalogDef economyCatalog;

        [Header("Runtime Components (Optional)")]
        [SerializeField] private GraphicsTierManager graphicsTierManager;
        [SerializeField] private ShaderWarmupRunner shaderWarmupRunner;

        private SaveRepository _saveRepository;
        private ProgressionStore _progressionStore;
        private PlayBillingAdapter _billingAdapter;
        private MaxMediationAdapter _mediationAdapter;
        private AnalyticsTelemetryAdapter _telemetryAdapter;
        private CloudLeaderboardAdapter _cloudLeaderboardAdapter;
        private EconomyService _economyService;
        private AddressablesBiomeLoader _biomeLoader;
        private RaceSessionController _boundRaceSession;
        private bool _servicesInitialized;
        private GameFlowState _state = GameFlowState.Boot;
        private RaceSessionResult _lastRaceResult;

        public static GameFlowController Instance { get; private set; }

        /// <summary>Gets the active game flow state.</summary>
        public GameFlowState State => _state;

        /// <summary>Gets whether persistent core services have been wired.</summary>
        public bool ServicesInitialized => _servicesInitialized;

        /// <summary>Gets the persistent JSON save repository.</summary>
        public SaveRepository SaveRepository => _saveRepository;

        /// <summary>Gets the reactive progression store.</summary>
        public ProgressionStore ProgressionStore => _progressionStore;

        /// <summary>Gets the economy service coordinating purchases and ads.</summary>
        public EconomyService EconomyService => _economyService;

        /// <summary>Gets the Google Play Billing / Unity IAP adapter.</summary>
        public PlayBillingAdapter BillingAdapter => _billingAdapter;

        /// <summary>Gets the AppLovin MAX rewarded mediation adapter.</summary>
        public MaxMediationAdapter MediationAdapter => _mediationAdapter;

        /// <summary>Gets the Firebase Analytics / Crashlytics / Remote Config adapter.</summary>
        public AnalyticsTelemetryAdapter TelemetryAdapter => _telemetryAdapter;

        /// <summary>Gets the Google Play Games Services v2 leaderboard/cloud save adapter.</summary>
        public CloudLeaderboardAdapter CloudLeaderboardAdapter => _cloudLeaderboardAdapter;

        /// <summary>Gets the Addressables / PAD biome scene loader.</summary>
        public AddressablesBiomeLoader BiomeLoader => _biomeLoader;

        /// <summary>Gets the bound graphics tier manager.</summary>
        public GraphicsTierManager GraphicsTierManager => graphicsTierManager;

        /// <summary>Gets the bound shader warmup runner.</summary>
        public ShaderWarmupRunner ShaderWarmupRunner => shaderWarmupRunner;

        /// <summary>Gets the most recent completed race result.</summary>
        public RaceSessionResult LastRaceResult => _lastRaceResult;

        /// <summary>Gets the configured catalog biomes array.</summary>
        public BiomeDef[] Biomes => biomes;

        /// <summary>Gets the configured catalog tracks array.</summary>
        public BiomeTrackDef[] Tracks => tracks;

        /// <summary>Gets the configured catalog vehicles array.</summary>
        public VehicleDef[] Vehicles => vehicles;

        /// <summary>Gets the configured economy catalog asset.</summary>
        public EconomyCatalogDef EconomyCatalog => economyCatalog;

        /// <summary>Raised when <see cref="State"/> transitions.</summary>
        public event Action<GameFlowState> StateChanged;

        /// <summary>Raised with shader warmup progress in [0, 1].</summary>
        public event Action<float> WarmupProgressChanged;

        /// <summary>Raised after core services finish initializing.</summary>
        public event Action ServicesReady;

        /// <summary>Raised when a race completes and <see cref="LastRaceResult"/> is populated.</summary>
        public event Action<RaceSessionResult> LastRaceResultReady;

        private void Awake()
        {
            if (Instance != null && Instance != this)
            {
                Destroy(gameObject);
                return;
            }

            Instance = this;
            if (persistAcrossScenes)
            {
                DontDestroyOnLoad(gameObject);
            }

            EnsureServicesInitialized();
        }

        private void Start()
        {
            if (autoBootOnStart && _state == GameFlowState.Boot)
            {
                StartBootSequence();
            }
        }

        private void OnDestroy()
        {
            UnbindRaceSession();
            if (shaderWarmupRunner != null)
            {
                shaderWarmupRunner.ProgressChanged -= HandleWarmupProgress;
            }
            if (Instance == this)
            {
                Instance = null;
            }
        }

        /// <summary>Initializes all persistent services (safe to call multiple times).</summary>
        public void EnsureServicesInitialized()
        {
            if (_servicesInitialized) return;
            _servicesInitialized = true;

            if (graphicsTierManager == null) graphicsTierManager = GraphicsTierManager.Instance ?? FindFirstObjectByType<GraphicsTierManager>();
            if (shaderWarmupRunner == null) shaderWarmupRunner = FindFirstObjectByType<ShaderWarmupRunner>();

            _saveRepository = new SaveRepository();
            _progressionStore = new ProgressionStore(_saveRepository);
            PlayerSaveData save = _progressionStore.Load();

            _telemetryAdapter = new AnalyticsTelemetryAdapter();
            _billingAdapter = new PlayBillingAdapter();
            _mediationAdapter = new MaxMediationAdapter(rewardedAdUnitId);
            _cloudLeaderboardAdapter = new CloudLeaderboardAdapter();
            _biomeLoader = new AddressablesBiomeLoader();
            _economyService = new EconomyService(_progressionStore, _billingAdapter, _mediationAdapter, _telemetryAdapter);

            RegisterBiomePacks();

            if (graphicsTierManager != null)
            {
                graphicsTierManager.ApplyTier((QualityTier)save.preferredQualityTier);
                graphicsTierManager.SetCalmMode(save.calmModeEnabled);
            }

            _telemetryAdapter.Initialize();
            StoreProductDto[] products = economyCatalog != null ? economyCatalog.storeProducts : Array.Empty<StoreProductDto>();
            _billingAdapter.Initialize(products);
            _mediationAdapter.Initialize();

            if (autoSignInCloud)
            {
                _cloudLeaderboardAdapter.SignIn();
            }

            ServicesReady?.Invoke();
        }

        /// <summary>Runs the Boot -&gt; ShaderWarmupRunner -&gt; Menu flow.</summary>
        public void StartBootSequence()
        {
            EnsureServicesInitialized();
            SetState(GameFlowState.WarmingShaders);

            if (shaderWarmupRunner != null)
            {
                shaderWarmupRunner.ProgressChanged -= HandleWarmupProgress;
                shaderWarmupRunner.ProgressChanged += HandleWarmupProgress;
                shaderWarmupRunner.BeginWarmup(HandleWarmupCompleted);
            }
            else
            {
                WarmupProgressChanged?.Invoke(1f);
                HandleWarmupCompleted();
            }
        }

        /// <summary>Transitions to the Menu scene/state.</summary>
        public void GoToMenu()
        {
            Time.timeScale = 1f;
            SetState(GameFlowState.Menu);
            LoadNamedSceneIfEnabled(menuSceneName);
        }

        /// <summary>Transitions to the Garage scene/state.</summary>
        public void GoToGarage()
        {
            Time.timeScale = 1f;
            SetState(GameFlowState.Garage);
            LoadNamedSceneIfEnabled(garageSceneName);
        }

        /// <summary>Loads the target biome scene via <see cref="AddressablesBiomeLoader"/> and transitions to Race.</summary>
        public void StartRace(BiomeTrackDef track = null, RashDifficulty difficulty = RashDifficulty.Street, bool loadScene = true)
        {
            EnsureServicesInitialized();
            Time.timeScale = 1f;

            string biomeId = track != null && !string.IsNullOrEmpty(track.heroBiomeId)
                ? track.heroBiomeId
                : defaultRaceBiomeId;

            if (track != null)
            {
                _progressionStore.SelectTrack(track.index);
            }

            if (!loadScene || !loadScenesOnTransition)
            {
                SetState(GameFlowState.Race);
                if (_boundRaceSession != null)
                {
                    BiomeDef biomeDef = FindBiomeById(biomeId);
                    VehicleDef vehicleDef = FindVehicleById(_progressionStore.Data.selectedVehicleId);
                    bool firstRunTutorial = _progressionStore.Data.totalBaitedCount == 0 && _progressionStore.Data.totalExitsCleared == 0;
                    _boundRaceSession.SetUseMetric(_progressionStore.Data.useMetricSpeed);
                    _boundRaceSession.StartRace(track, biomeDef, vehicleDef, difficulty, firstRunTutorial);
                }
                return;
            }

            SetState(GameFlowState.LoadingRace);
            _biomeLoader.LoadBiomeScene(biomeId, LoadSceneMode.Single, ok =>
            {
                SetState(ok ? GameFlowState.Race : GameFlowState.Menu);
                if (ok)
                {
                    RaceSessionController session = FindFirstObjectByType<RaceSessionController>();
                    if (session != null)
                    {
                        BindRaceSession(session);
                        BiomeDef biomeDef = FindBiomeById(biomeId);
                        VehicleDef vehicleDef = FindVehicleById(_progressionStore.Data.selectedVehicleId);
                        bool firstRunTutorial = _progressionStore.Data.totalBaitedCount == 0 && _progressionStore.Data.totalExitsCleared == 0;
                        session.SetUseMetric(_progressionStore.Data.useMetricSpeed);
                        session.StartRace(track, biomeDef, vehicleDef, difficulty, firstRunTutorial);
                    }
                }
            });
        }

        /// <summary>Binds an active <see cref="RaceSessionController"/> for telemetry and completion persistence.</summary>
        public void BindRaceSession(RaceSessionController session)
        {
            if (_boundRaceSession == session) return;
            UnbindRaceSession();
            _boundRaceSession = session;
            if (_boundRaceSession != null)
            {
                _boundRaceSession.SessionEnded += HandleRaceCompleted;
                _boundRaceSession.EventBus.Subscribe<ExitResultEvent>(HandleExitResultEvent);
            }
        }

        /// <summary>Unbinds the currently tracked <see cref="RaceSessionController"/>.</summary>
        public void UnbindRaceSession()
        {
            if (_boundRaceSession == null) return;
            _boundRaceSession.SessionEnded -= HandleRaceCompleted;
            _boundRaceSession.EventBus.Unsubscribe<ExitResultEvent>(HandleExitResultEvent);
            _boundRaceSession = null;
        }

        /// <summary>Persists race results, logs telemetry, submits leaderboard score, and enters Results state.</summary>
        public void HandleRaceCompleted(RaceSessionResult result)
        {
            EnsureServicesInitialized();
            _lastRaceResult = result;

            _progressionStore.RecordRaceResult(
                cashEarned: result.CashEarned,
                baitedCount: result.BaitedCount,
                exitsCleared: result.ExitsCleared,
                score: result.Score,
                ratingDelta: result.RatingDelta);

            _telemetryAdapter.LogRaceComplete(
                biomeId: result.BiomeId,
                cashEarned: result.CashEarned,
                baitedCount: result.BaitedCount,
                exitsCleared: result.ExitsCleared,
                avgFps: result.AvgFps);

            _cloudLeaderboardAdapter.SubmitScore(leaderboardId, result.Score);
            string json = JsonUtility.ToJson(_progressionStore.Data, prettyPrint: false);
            _cloudLeaderboardAdapter.SaveCloudSnapshot(cloudSaveSlotName, json);

            SetState(GameFlowState.Results);
            LastRaceResultReady?.Invoke(result);
        }

        /// <summary>Updates quality tier across both runtime graphics manager and persistent save.</summary>
        public void SetQualityTier(QualityTier tier)
        {
            EnsureServicesInitialized();
            _progressionStore.SetQualityTier(tier);
            if (graphicsTierManager != null)
            {
                graphicsTierManager.ApplyTier(tier);
            }
        }

        /// <summary>Updates Calm Mode across both runtime graphics manager and persistent save.</summary>
        public void SetCalmMode(bool enabled)
        {
            EnsureServicesInitialized();
            _progressionStore.SetCalmMode(enabled);
            if (graphicsTierManager != null)
            {
                graphicsTierManager.SetCalmMode(enabled);
            }
        }

        /// <summary>Persists preferred camera preset.</summary>
        public void SetCameraPreset(CameraPreset preset)
        {
            EnsureServicesInitialized();
            _progressionStore.SetCameraPreset(preset);
        }

        /// <summary>Persists metric vs imperial speed display preference.</summary>
        public void SetUseMetric(bool useMetric)
        {
            EnsureServicesInitialized();
            _progressionStore.SetUseMetric(useMetric);
            if (_boundRaceSession != null)
            {
                _boundRaceSession.SetUseMetric(useMetric);
            }
        }

        private void RegisterBiomePacks()
        {
            if (biomes == null) return;
            for (int i = 0; i < biomes.Length; i++)
            {
                BiomeDef b = biomes[i];
                if (b == null || string.IsNullOrWhiteSpace(b.id)) continue;
                BiomeDeliveryTier tier = ParseDeliveryTier(b.padDeliveryMode);
                _biomeLoader.RegisterPack(b.id, b.id, tier);
            }
        }

        private void HandleWarmupProgress(float progress)
        {
            WarmupProgressChanged?.Invoke(progress);
        }

        private void HandleWarmupCompleted()
        {
            if (shaderWarmupRunner != null)
            {
                shaderWarmupRunner.ProgressChanged -= HandleWarmupProgress;
            }
            GoToMenu();
        }

        private void HandleExitResultEvent(ExitResultEvent evt)
        {
            _telemetryAdapter?.LogExitResult(evt.Rating, evt.ExitName, evt.CashDelta);
        }

        private void LoadNamedSceneIfEnabled(string sceneName)
        {
            if (!loadScenesOnTransition || string.IsNullOrWhiteSpace(sceneName)) return;
            if (string.Equals(SceneManager.GetActiveScene().name, sceneName, StringComparison.Ordinal)) return;
            if (Application.CanStreamedLevelBeLoaded(sceneName))
            {
                SceneManager.LoadSceneAsync(sceneName, LoadSceneMode.Single);
            }
        }

        private BiomeDef FindBiomeById(string biomeId)
        {
            if (biomes == null || string.IsNullOrEmpty(biomeId)) return null;
            for (int i = 0; i < biomes.Length; i++)
            {
                if (biomes[i] != null && string.Equals(biomes[i].id, biomeId, StringComparison.OrdinalIgnoreCase))
                {
                    return biomes[i];
                }
            }
            return null;
        }

        private VehicleDef FindVehicleById(int vehicleId)
        {
            if (vehicles == null) return null;
            for (int i = 0; i < vehicles.Length; i++)
            {
                if (vehicles[i] != null && vehicles[i].id == vehicleId)
                {
                    return vehicles[i];
                }
            }
            return vehicles.Length > 0 ? vehicles[0] : null;
        }

        private void SetState(GameFlowState next)
        {
            if (_state == next) return;
            _state = next;
            StateChanged?.Invoke(_state);
        }

        private static BiomeDeliveryTier ParseDeliveryTier(string mode)
        {
            if (string.Equals(mode, "fast-follow", StringComparison.OrdinalIgnoreCase))
            {
                return BiomeDeliveryTier.FastFollow;
            }
            if (string.Equals(mode, "on-demand", StringComparison.OrdinalIgnoreCase))
            {
                return BiomeDeliveryTier.OnDemand;
            }
            return BiomeDeliveryTier.InstallTime;
        }
    }
}
