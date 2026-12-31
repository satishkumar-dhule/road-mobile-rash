using System;
using SignalTrap.Core;
using SignalTrap.Gameplay;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.UI
{
    /// <summary>
    /// Thin Wave 2 integration bridge wiring <see cref="RaceSessionController"/>,
    /// <see cref="PlayerInputController"/>, <see cref="VehicleController"/>,
    /// <see cref="LiveViewCameraRig"/>, and <see cref="GraphicsTierManager"/> to
    /// <see cref="RaceHudController"/> and <see cref="DashClusterController"/>.
    /// Lives in <c>SignalTrap.UI</c> to keep all assembly dependencies strictly acyclic.
    /// </summary>
    public sealed class RaceUiBridge : MonoBehaviour
    {
        [Header("Gameplay References (auto-resolved once if empty)")]
        [SerializeField] private RaceSessionController raceSession;
        [SerializeField] private PlayerInputController inputController;
        [SerializeField] private VehicleController vehicleController;
        [SerializeField] private LiveViewCameraRig cameraRig;
        [SerializeField] private GraphicsTierManager graphicsTierManager;

        [Header("UI References (auto-resolved once if empty)")]
        [SerializeField] private RaceHudController raceHud;
        [SerializeField] private DashClusterController dashCluster;

        [Header("Display Settings")]
        [SerializeField] private float hudTelemetryHz = 30f;

        private bool _subscribed;
        private float _telemetryAccumulator;
        private int _lastDashcamSecond = -1;
        private int _lastDashcamHeat = -1;
        private string _cachedDashcamMeta = "REC 00:00";

        private void Awake()
        {
            ResolveReferences();
        }

        private void OnEnable()
        {
            ResolveReferences();
            Subscribe();
            PushTelemetryImmediate();
        }

        private void OnDisable()
        {
            Unsubscribe();
        }

        private void Update()
        {
            if (raceSession == null) return;

            float interval = hudTelemetryHz > 1f ? 1f / hudTelemetryHz : 0.0333f;
            _telemetryAccumulator += Time.unscaledDeltaTime;
            if (_telemetryAccumulator < interval) return;

            _telemetryAccumulator = 0f;
            PushTelemetryImmediate();
        }

        /// <summary>Explicitly binds runtime references and refreshes subscriptions.</summary>
        public void Bind(
            RaceSessionController session,
            RaceHudController hud,
            DashClusterController cluster = null,
            PlayerInputController input = null,
            VehicleController vehicle = null,
            LiveViewCameraRig rig = null,
            GraphicsTierManager tierManager = null)
        {
            Unsubscribe();

            raceSession = session;
            raceHud = hud;
            dashCluster = cluster;
            inputController = input;
            vehicleController = vehicle;
            cameraRig = rig;
            graphicsTierManager = tierManager;

            ResolveReferences();
            Subscribe();
            PushTelemetryImmediate();
        }

        private void ResolveReferences()
        {
            if (raceSession == null)
            {
                raceSession = FindFirstObjectByType<RaceSessionController>();
            }
            if (inputController == null)
            {
                inputController = FindFirstObjectByType<PlayerInputController>();
            }
            if (vehicleController == null)
            {
                vehicleController = FindFirstObjectByType<VehicleController>();
            }
            if (cameraRig == null)
            {
                cameraRig = FindFirstObjectByType<LiveViewCameraRig>();
            }
            if (graphicsTierManager == null)
            {
                graphicsTierManager = FindFirstObjectByType<GraphicsTierManager>();
            }
            if (raceHud == null)
            {
                raceHud = GetComponent<RaceHudController>() ?? FindFirstObjectByType<RaceHudController>();
            }
            if (dashCluster == null)
            {
                dashCluster = GetComponent<DashClusterController>() ?? FindFirstObjectByType<DashClusterController>();
            }
        }

        private void Subscribe()
        {
            if (_subscribed) return;
            _subscribed = true;

            if (raceHud != null)
            {
                raceHud.PauseRequested += HandlePauseRequested;
                raceHud.ResumeRequested += HandleResumeRequested;
                raceHud.RestartRequested += HandleRestartRequested;
                raceHud.MenuRequested += HandleMenuRequested;
                raceHud.ToggleCalmRequested += HandleToggleCalmRequested;
                raceHud.CycleCameraRequested += HandleCycleCameraRequested;
                raceHud.SignalLeftRequested += HandleSignalLeftRequested;
                raceHud.SignalRightRequested += HandleSignalRightRequested;
                raceHud.BrakeChanged += HandleBrakeChanged;
                raceHud.NitroChanged += HandleNitroChanged;
                raceHud.ShareKarmaRequested += HandleShareKarmaRequested;
            }

            if (raceSession != null)
            {
                raceSession.StateChanged += HandleSessionStateChanged;
                raceSession.SessionEnded += HandleSessionEnded;
            }

            if (GameFlowController.Instance != null && raceSession != null)
            {
                GameFlowController.Instance.BindRaceSession(raceSession);
            }
        }

        private void Unsubscribe()
        {
            if (!_subscribed) return;
            _subscribed = false;

            if (raceHud != null)
            {
                raceHud.PauseRequested -= HandlePauseRequested;
                raceHud.ResumeRequested -= HandleResumeRequested;
                raceHud.RestartRequested -= HandleRestartRequested;
                raceHud.MenuRequested -= HandleMenuRequested;
                raceHud.ToggleCalmRequested -= HandleToggleCalmRequested;
                raceHud.CycleCameraRequested -= HandleCycleCameraRequested;
                raceHud.SignalLeftRequested -= HandleSignalLeftRequested;
                raceHud.SignalRightRequested -= HandleSignalRightRequested;
                raceHud.BrakeChanged -= HandleBrakeChanged;
                raceHud.NitroChanged -= HandleNitroChanged;
                raceHud.ShareKarmaRequested -= HandleShareKarmaRequested;
            }

            if (raceSession != null)
            {
                raceSession.StateChanged -= HandleSessionStateChanged;
                raceSession.SessionEnded -= HandleSessionEnded;
            }
        }

        private void PushTelemetryImmediate()
        {
            if (raceSession == null) return;

            SignalTrapTelemetry st = raceSession.Telemetry;
            RaceSessionState state = raceSession.State;
            CameraPreset activeCam = cameraRig != null ? cameraRig.ActivePreset : CameraPreset.LiveCam;
            bool calmMode = graphicsTierManager != null
                ? graphicsTierManager.CalmModeEnabled
                : (cameraRig != null && cameraRig.IsComfortModeEffective);

            int sec = Mathf.Max(0, Mathf.FloorToInt(raceSession.ElapsedRaceSec));
            if (sec != _lastDashcamSecond || raceSession.HeatLevel != _lastDashcamHeat)
            {
                _lastDashcamSecond = sec;
                _lastDashcamHeat = raceSession.HeatLevel;
                int mm = sec / 60;
                int ss = sec % 60;
                _cachedDashcamMeta = $"{mm:00}:{ss:00} · H{raceSession.HeatLevel}";
            }

            if (raceHud != null)
            {
                bool dashcamBlink = (sec & 1) == 0;
                var hudData = new RaceHudTelemetry
                {
                    SpeedMph = raceSession.SpeedMph,
                    UseMetricSpeed = raceSession.IsUsingMetric,
                    Gear = raceSession.Gear,
                    NitroNormalized = raceSession.Nitro01,
                    HealthNormalized = raceSession.Health01,
                    HeatLevel = raceSession.HeatLevel,
                    BustProgress = raceSession.BustProgress01,
                    IsBusting = raceSession.BustProgress01 > 0.01f && state == RaceSessionState.Racing,
                    IsBusted = state == RaceSessionState.Busted || state == RaceSessionState.BustedSlowMo,
                    IsEvaded = raceSession.StealthRemainingSec > 0f,
                    IsWrecked = state == RaceSessionState.Wrecked || state == RaceSessionState.WreckedSlowMo,
                    ActiveCamera = activeCam,
                    CalmModeEnabled = calmMode,
                    DashcamBlinkOn = dashcamBlink,
                    DashcamMeta = _cachedDashcamMeta,
                    SignalTrap = st
                };
                raceHud.ApplyTelemetry(in hudData);
            }

            if (dashCluster != null)
            {
                float idleRpm = 1350f;
                float redlineRpm = 8000f;
                string driveMode = "STREET";

                if (vehicleController != null)
                {
                    VehicleDef def = vehicleController.ActiveVehicleDef;
                    if (def != null)
                    {
                        idleRpm = def.idleRpm > 0 ? def.idleRpm : idleRpm;
                        redlineRpm = def.redlineRpm > idleRpm ? def.redlineRpm : redlineRpm;
                        if (!string.IsNullOrEmpty(def.vehicleClass))
                        {
                            driveMode = def.vehicleClass;
                        }
                    }
                    else
                    {
                        VehicleDefDto dto = vehicleController.ActiveVehicleDto;
                        if (dto != null)
                        {
                            idleRpm = dto.idleRpm > 0 ? dto.idleRpm : idleRpm;
                            redlineRpm = dto.redlineRpm > idleRpm ? dto.redlineRpm : redlineRpm;
                            if (!string.IsNullOrEmpty(dto.vehicleClass))
                            {
                                driveMode = dto.vehicleClass;
                            }
                        }
                    }
                }

                float rpm = Mathf.Lerp(idleRpm, redlineRpm, Mathf.Clamp01(raceSession.RpmNormalized));
                var dashData = new DashClusterTelemetry
                {
                    SpeedMph = raceSession.SpeedMph,
                    UseMetricSpeed = raceSession.IsUsingMetric,
                    Rpm = rpm,
                    IdleRpm = idleRpm,
                    RedlineRpm = redlineRpm,
                    Gear = raceSession.Gear,
                    ActiveSignal = st.ActiveSignal,
                    SignalBlinkOn = st.SignalBlinkOn,
                    AbsActive = vehicleController != null && vehicleController.IsBraking && raceSession.SpeedMph > 12f,
                    CheckEngineWarning = raceSession.Health01 < 0.3f,
                    HeatLevel = raceSession.HeatLevel,
                    IsBusting = raceSession.BustProgress01 > 0.01f,
                    NitroNormalized = raceSession.Nitro01,
                    HealthNormalized = raceSession.Health01,
                    NitroActive = vehicleController != null && vehicleController.IsNitroActive,
                    DriveModeLabel = driveMode
                };
                dashCluster.ApplyTelemetry(in dashData);
            }
        }

        private void HandleSessionStateChanged(RaceSessionState state)
        {
            if (raceHud == null) return;
            raceHud.SetPaused(state == RaceSessionState.Paused);
            if (state == RaceSessionState.Countdown || state == RaceSessionState.Racing)
            {
                raceHud.HideSummary();
            }
        }

        private void HandleSessionEnded(RaceSessionResult result)
        {
            if (raceHud == null) return;
            var summary = new RaceSummaryViewData
            {
                BadgeText = result.Victory ? "CLEAN EXIT" : result.EndReason.ToUpperInvariant(),
                TitleText = result.Victory ? "SIGNAL TRAP CLEARED" : "RUN ENDED",
                CashEarned = result.CashEarned,
                BaitedCount = result.BaitedCount,
                ExitsCleared = result.ExitsCleared,
                TotalExits = Mathf.Max(result.ExitsCleared + result.ExitsMissed, result.ExitsCleared)
            };
            raceHud.ShowSummary(in summary);
        }

        private void HandlePauseRequested()
        {
            raceSession?.PauseSession();
        }

        private void HandleResumeRequested()
        {
            raceSession?.ResumeSession();
        }

        private void HandleRestartRequested()
        {
            raceHud?.HideSummary();
            raceSession?.RestartSession();
        }

        private void HandleMenuRequested()
        {
            if (GameFlowController.Instance != null)
            {
                GameFlowController.Instance.GoToMenu();
            }
        }

        private void HandleToggleCalmRequested()
        {
            bool current = graphicsTierManager != null
                ? graphicsTierManager.CalmModeEnabled
                : (cameraRig != null && cameraRig.IsComfortModeEffective);
            bool next = !current;

            if (GameFlowController.Instance != null)
            {
                GameFlowController.Instance.SetCalmMode(next);
            }
            else
            {
                graphicsTierManager?.SetCalmMode(next);
                cameraRig?.SetComfortMode(next);
            }

            PushTelemetryImmediate();
        }

        private void HandleCycleCameraRequested()
        {
            if (cameraRig == null) return;
            cameraRig.CyclePreset();
            GameFlowController.Instance?.SetCameraPreset(cameraRig.ActivePreset);
            PushTelemetryImmediate();
        }

        private void HandleSignalLeftRequested()
        {
            inputController?.TriggerBlinkerLeft();
        }

        private void HandleSignalRightRequested()
        {
            inputController?.TriggerBlinkerRight();
        }

        private void HandleBrakeChanged(bool active)
        {
            inputController?.SetBrakeHeld(active);
        }

        private void HandleNitroChanged(bool active)
        {
            inputController?.SetNitroHeld(active);
        }

        private void HandleShareKarmaRequested()
        {
            if (raceSession == null) return;
            string summary = $"Signal Trap: {raceSession.BaitedCount} baited, {raceSession.ExitsCleared} clean exits, {raceSession.Score} pts.";
            GUIUtility.systemCopyBuffer = summary;
            if (GameFlowController.Instance != null && GameFlowController.Instance.TelemetryAdapter != null)
            {
                GameFlowController.Instance.TelemetryAdapter.LogEvent("share_karma_copied");
            }
        }
    }
}
