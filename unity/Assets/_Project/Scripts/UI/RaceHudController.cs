using System;
using SignalTrap.Core;
using UnityEngine;
using UnityEngine.UIElements;

namespace SignalTrap.UI
{
    public struct RaceHudTelemetry
    {
        public float SpeedMph;
        public bool UseMetricSpeed;
        public int Gear;
        public float NitroNormalized;
        public float HealthNormalized;
        public int HeatLevel;
        public float BustProgress;
        public bool IsBusting;
        public bool IsBusted;
        public bool IsEvaded;
        public bool IsWrecked;
        public CameraPreset ActiveCamera;
        public bool CalmModeEnabled;
        public bool DashcamBlinkOn;
        public string DashcamMeta;
        public SignalTrapTelemetry SignalTrap;
    }

    public struct RaceSummaryViewData
    {
        public string BadgeText;
        public string TitleText;
        public int CashEarned;
        public int BaitedCount;
        public int ExitsCleared;
        public int TotalExits;
    }

    /// <summary>
    /// UI Toolkit controller for RaceHud.uxml.
    /// Implements zero-alloc HUD updates, C# portrait element reordering,
    /// and clean events/methods for Wave 2 RaceUiBridge integration.
    /// </summary>
    [RequireComponent(typeof(UIDocument))]
    public sealed class RaceHudController : MonoBehaviour
    {
        private const int MaxCachedSpeed = 500;
        private static readonly string[] HeatStrings = { "HEAT 0", "HEAT 1", "HEAT 2", "HEAT 3" };
        private static readonly string[] GearStrings = { "R", "N", "1", "2", "3", "4", "5", "6", "7", "8" };

        private static string[] _speedStrings;

        private UIDocument _document;
        private VisualElement _hudRoot;
        private VisualElement _topBar;
        private VisualElement _heatPanel;
        private Label _heatLabel;
        private Label _bustStateLabel;
        private VisualElement _heatPipsRow;
        private VisualElement _heatPip1;
        private VisualElement _heatPip2;
        private VisualElement _heatPip3;
        private VisualElement _bustBarTrack;
        private VisualElement _bustBarFill;

        private VisualElement _exitBanner;
        private Label _exitArrowLeft;
        private Label _exitTitleLabel;
        private Label _exitDistanceLabel;
        private Label _exitSideLabel;
        private Label _exitArrowRight;

        private VisualElement _cornerActions;
        private Button _calmToggleButton;
        private Button _camToggleButton;
        private Button _pauseButton;

        private VisualElement _midOverlay;
        private VisualElement _exitStamp;
        private Label _exitStampTitle;
        private Label _exitStampSub;

        private VisualElement _reactionPipSlot;
        private VisualElement _pipAccentBar;
        private VisualElement _pipCarSwatch;
        private Label _pipBadgeLabel;
        private Label _pipDriverLine;
        private VisualElement _pipTimerFill;

        private VisualElement _dashcamStamp;
        private Label _dashcamRecDot;
        private Label _dashcamMetaLabel;

        private VisualElement _bottomBar;
        private VisualElement _signalControls;
        private Button _signalLeftButton;
        private Button _signalRightButton;
        private VisualElement _speedCluster;
        private VisualElement _nitroBarFill;
        private VisualElement _healthBarFill;
        private Label _hudBlinkLeft;
        private Label _gearLabel;
        private Label _hudBlinkRight;
        private Label _speedValueLabel;
        private Label _speedUnitLabel;
        private VisualElement _actionControls;
        private Button _nitroButton;
        private Button _brakeButton;

        private VisualElement _summaryOverlay;
        private Label _summaryBadge;
        private Label _summaryTitle;
        private Label _summaryCash;
        private Label _summaryBaited;
        private Label _summaryExits;
        private Button _shareKarmaButton;
        private Button _raceAgainButton;
        private Button _returnMenuButton;

        private bool _isBound;
        private bool _isPortrait;
        private bool _isPaused;
        private bool _nitroHeld;
        private bool _brakeHeld;

        // Telemetry caches to prevent per-frame string allocations
        private int _lastSpeedDisplay = -1;
        private int _lastGear = int.MinValue;
        private int _lastUseMetric = -1;
        private int _lastHeatLevel = -1;
        private int _lastCalmHeat = -1;
        private string _lastBustStateText;
        private int _lastExitNumber = -1;
        private string _lastExitName;
        private int _lastExitDistanceM = int.MinValue;
        private int _lastExitRightSide = -1;
        private int _lastPipVehicleId = int.MinValue;
        private int _lastPipBaited = -1;
        private string _lastPipLine;
        private MergeQuality _lastStampQuality = (MergeQuality)(-1);
        private string _lastStampExitName;
        private int _lastStampCash = int.MinValue;
        private int _lastCameraPreset = -1;
        private int _lastCalmMode = -1;
        private string _lastDashcamMeta;

        public bool IsPortrait => _isPortrait;
        public bool IsPaused => _isPaused;

        public event Action PauseRequested;
        public event Action ResumeRequested;
        public event Action RestartRequested;
        public event Action MenuRequested;
        public event Action ToggleCalmRequested;
        public event Action CycleCameraRequested;
        public event Action SignalLeftRequested;
        public event Action SignalRightRequested;
        public event Action BrakeRequested;
        public event Action<bool> BrakeChanged;
        public event Action NitroRequested;
        public event Action<bool> NitroChanged;
        public event Action ShareKarmaRequested;

        private void Awake()
        {
            _document = GetComponent<UIDocument>();
            EnsureSpeedStringCache();
        }

        private void OnEnable()
        {
            Rebind();
        }

        private void OnDisable()
        {
            ReleaseHoldInputs();
            UnbindEvents();
        }

        public void Rebind()
        {
            if (_document == null)
            {
                _document = GetComponent<UIDocument>();
            }

            EnsureSpeedStringCache();
            UnbindEvents();
            ResetCaches();

            VisualElement root = _document != null ? _document.rootVisualElement : null;
            if (root == null)
            {
                _isBound = false;
                return;
            }

            _hudRoot = root.Q<VisualElement>("race-hud-root") ?? root;
            _topBar = root.Q<VisualElement>("top-bar");
            _heatPanel = root.Q<VisualElement>("heat-panel");
            _heatLabel = root.Q<Label>("heat-label");
            _bustStateLabel = root.Q<Label>("bust-state-label");
            _heatPipsRow = root.Q<VisualElement>("heat-pips-row");
            _heatPip1 = root.Q<VisualElement>("heat-pip-1");
            _heatPip2 = root.Q<VisualElement>("heat-pip-2");
            _heatPip3 = root.Q<VisualElement>("heat-pip-3");
            _bustBarTrack = root.Q<VisualElement>("bust-bar-track");
            _bustBarFill = root.Q<VisualElement>("bust-bar-fill");

            _exitBanner = root.Q<VisualElement>("exit-banner");
            _exitArrowLeft = root.Q<Label>("exit-arrow-left");
            _exitTitleLabel = root.Q<Label>("exit-title-label");
            _exitDistanceLabel = root.Q<Label>("exit-distance-label");
            _exitSideLabel = root.Q<Label>("exit-side-label");
            _exitArrowRight = root.Q<Label>("exit-arrow-right");

            _cornerActions = root.Q<VisualElement>("corner-actions");
            _calmToggleButton = root.Q<Button>("btn-calm-toggle");
            _camToggleButton = root.Q<Button>("btn-cam-toggle");
            _pauseButton = root.Q<Button>("btn-pause");

            _midOverlay = root.Q<VisualElement>("mid-overlay");
            _exitStamp = root.Q<VisualElement>("exit-stamp");
            _exitStampTitle = root.Q<Label>("exit-stamp-title");
            _exitStampSub = root.Q<Label>("exit-stamp-sub");

            _reactionPipSlot = root.Q<VisualElement>("reaction-pip-slot");
            _pipAccentBar = root.Q<VisualElement>("pip-accent-bar");
            _pipCarSwatch = root.Q<VisualElement>("pip-car-swatch");
            _pipBadgeLabel = root.Q<Label>("pip-badge-label");
            _pipDriverLine = root.Q<Label>("pip-driver-line");
            _pipTimerFill = root.Q<VisualElement>("pip-timer-fill");

            _dashcamStamp = root.Q<VisualElement>("dashcam-stamp");
            _dashcamRecDot = root.Q<Label>("dashcam-rec-dot");
            _dashcamMetaLabel = root.Q<Label>("dashcam-meta-label");

            _bottomBar = root.Q<VisualElement>("bottom-bar");
            _signalControls = root.Q<VisualElement>("signal-controls");
            _signalLeftButton = root.Q<Button>("btn-signal-left");
            _signalRightButton = root.Q<Button>("btn-signal-right");
            _speedCluster = root.Q<VisualElement>("speed-cluster");
            _nitroBarFill = root.Q<VisualElement>("nitro-bar-fill");
            _healthBarFill = root.Q<VisualElement>("health-bar-fill");
            _hudBlinkLeft = root.Q<Label>("hud-blink-left");
            _gearLabel = root.Q<Label>("gear-label");
            _hudBlinkRight = root.Q<Label>("hud-blink-right");
            _speedValueLabel = root.Q<Label>("speed-value-label");
            _speedUnitLabel = root.Q<Label>("speed-unit-label");
            _actionControls = root.Q<VisualElement>("action-controls");
            _nitroButton = root.Q<Button>("btn-nitro");
            _brakeButton = root.Q<Button>("btn-brake");

            _summaryOverlay = root.Q<VisualElement>("race-summary-overlay");
            _summaryBadge = root.Q<Label>("summary-badge");
            _summaryTitle = root.Q<Label>("summary-title");
            _summaryCash = root.Q<Label>("summary-cash");
            _summaryBaited = root.Q<Label>("summary-baited");
            _summaryExits = root.Q<Label>("summary-exits");
            _shareKarmaButton = root.Q<Button>("btn-share-karma");
            _raceAgainButton = root.Q<Button>("btn-race-again");
            _returnMenuButton = root.Q<Button>("btn-return-menu");

            BindEvents();
            _isBound = true;

            EvaluateOrientation(_hudRoot.layout);
            SetPaused(_isPaused);
            HideSummary();
        }

        public void ApplyTelemetry(in RaceHudTelemetry telemetry)
        {
            if (!_isBound)
            {
                return;
            }

            UpdateSpeedAndGear(telemetry.SpeedMph, telemetry.UseMetricSpeed, telemetry.Gear);
            UpdateBars(telemetry.NitroNormalized, telemetry.HealthNormalized);
            UpdateSignalIndicators(telemetry.SignalTrap.ActiveSignal, telemetry.SignalTrap.SignalBlinkOn);
            UpdateHeatAndBust(
                telemetry.HeatLevel,
                telemetry.BustProgress,
                telemetry.IsBusting,
                telemetry.IsBusted,
                telemetry.IsEvaded,
                telemetry.IsWrecked,
                telemetry.CalmModeEnabled);
            UpdateExitBanner(telemetry.SignalTrap.ExitObjective, telemetry.SignalTrap.ExitDistanceM);
            UpdateExitStamp(telemetry.SignalTrap.ExitStamp);
            UpdateReactionPip(telemetry.SignalTrap.ReactionPip);
            UpdateModeAndDashcam(
                telemetry.ActiveCamera,
                telemetry.CalmModeEnabled,
                telemetry.DashcamBlinkOn,
                telemetry.DashcamMeta);
        }

        public void ShowSummary(in RaceSummaryViewData summary)
        {
            if (!_isBound)
            {
                return;
            }

            if (_summaryBadge != null)
            {
                _summaryBadge.text = string.IsNullOrEmpty(summary.BadgeText) ? "RUN COMPLETE" : summary.BadgeText;
            }
            if (_summaryTitle != null)
            {
                _summaryTitle.text = string.IsNullOrEmpty(summary.TitleText) ? "CORRIDOR COMPLETE" : summary.TitleText;
            }
            if (_summaryCash != null)
            {
                _summaryCash.text = $"+${Mathf.Max(0, summary.CashEarned):N0}";
            }
            if (_summaryBaited != null)
            {
                _summaryBaited.text = Mathf.Max(0, summary.BaitedCount).ToString();
            }
            if (_summaryExits != null)
            {
                _summaryExits.text = summary.TotalExits > 0
                    ? $"{Mathf.Max(0, summary.ExitsCleared)} / {summary.TotalExits}"
                    : Mathf.Max(0, summary.ExitsCleared).ToString();
            }

            _summaryOverlay?.RemoveFromClassList("hidden");
        }

        public void HideSummary()
        {
            _summaryOverlay?.AddToClassList("hidden");
        }

        public void SetPaused(bool paused)
        {
            _isPaused = paused;
            if (_pauseButton != null)
            {
                _pauseButton.text = paused ? "▶" : "II";
            }
            if (paused)
            {
                ReleaseHoldInputs();
            }
        }

        public void SetPortraitLayout(bool isPortrait)
        {
            _isPortrait = isPortrait;
            if (_hudRoot != null)
            {
                _hudRoot.EnableInClassList("is-portrait", isPortrait);
            }

            ApplyPortraitElementOrdering(isPortrait);
        }

        public void TriggerPause()
        {
            SetPaused(true);
            PauseRequested?.Invoke();
        }

        public void TriggerResume()
        {
            SetPaused(false);
            ResumeRequested?.Invoke();
        }

        public void TriggerBrake(bool active)
        {
            if (_brakeHeld == active)
            {
                return;
            }

            _brakeHeld = active;
            BrakeChanged?.Invoke(active);
            if (active)
            {
                BrakeRequested?.Invoke();
            }
        }

        public void TriggerNitro(bool active)
        {
            if (_nitroHeld == active)
            {
                return;
            }

            _nitroHeld = active;
            NitroChanged?.Invoke(active);
            if (active)
            {
                NitroRequested?.Invoke();
            }
        }

        private void ApplyPortraitElementOrdering(bool isPortrait)
        {
            // Unity Yoga does not support CSS `order:`, so reorder children directly in C#.
            if (_topBar != null && _exitBanner != null && _exitBanner.parent == _topBar)
            {
                if (isPortrait)
                {
                    _exitBanner.BringToFront();
                }
                else if (_topBar.IndexOf(_exitBanner) != 1)
                {
                    _exitBanner.RemoveFromHierarchy();
                    _topBar.Insert(Mathf.Min(1, _topBar.childCount), _exitBanner);
                }
            }

            if (_bottomBar != null && _speedCluster != null && _speedCluster.parent == _bottomBar)
            {
                if (isPortrait)
                {
                    _speedCluster.SendToBack();
                }
                else if (_bottomBar.IndexOf(_speedCluster) != 1)
                {
                    _speedCluster.RemoveFromHierarchy();
                    _bottomBar.Insert(Mathf.Min(1, _bottomBar.childCount), _speedCluster);
                }
            }
        }

        private void BindEvents()
        {
            if (_hudRoot != null)
            {
                _hudRoot.RegisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_calmToggleButton != null)
            {
                _calmToggleButton.clicked += OnCalmToggleClicked;
            }
            if (_camToggleButton != null)
            {
                _camToggleButton.clicked += OnCamToggleClicked;
            }
            if (_pauseButton != null)
            {
                _pauseButton.clicked += OnPauseClicked;
            }
            if (_signalLeftButton != null)
            {
                _signalLeftButton.clicked += OnSignalLeftClicked;
            }
            if (_signalRightButton != null)
            {
                _signalRightButton.clicked += OnSignalRightClicked;
            }
            if (_nitroButton != null)
            {
                _nitroButton.RegisterCallback<PointerDownEvent>(OnNitroPointerDown, TrickleDown.TrickleDown);
                _nitroButton.RegisterCallback<PointerUpEvent>(OnNitroPointerUp, TrickleDown.TrickleDown);
                _nitroButton.RegisterCallback<PointerLeaveEvent>(OnNitroPointerLeave);
                _nitroButton.RegisterCallback<PointerCancelEvent>(OnNitroPointerCancel);
            }
            if (_brakeButton != null)
            {
                _brakeButton.RegisterCallback<PointerDownEvent>(OnBrakePointerDown, TrickleDown.TrickleDown);
                _brakeButton.RegisterCallback<PointerUpEvent>(OnBrakePointerUp, TrickleDown.TrickleDown);
                _brakeButton.RegisterCallback<PointerLeaveEvent>(OnBrakePointerLeave);
                _brakeButton.RegisterCallback<PointerCancelEvent>(OnBrakePointerCancel);
            }
            if (_shareKarmaButton != null)
            {
                _shareKarmaButton.clicked += OnShareKarmaClicked;
            }
            if (_raceAgainButton != null)
            {
                _raceAgainButton.clicked += OnRaceAgainClicked;
            }
            if (_returnMenuButton != null)
            {
                _returnMenuButton.clicked += OnReturnMenuClicked;
            }
        }

        private void UnbindEvents()
        {
            if (_hudRoot != null)
            {
                _hudRoot.UnregisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_calmToggleButton != null)
            {
                _calmToggleButton.clicked -= OnCalmToggleClicked;
            }
            if (_camToggleButton != null)
            {
                _camToggleButton.clicked -= OnCamToggleClicked;
            }
            if (_pauseButton != null)
            {
                _pauseButton.clicked -= OnPauseClicked;
            }
            if (_signalLeftButton != null)
            {
                _signalLeftButton.clicked -= OnSignalLeftClicked;
            }
            if (_signalRightButton != null)
            {
                _signalRightButton.clicked -= OnSignalRightClicked;
            }
            if (_nitroButton != null)
            {
                _nitroButton.UnregisterCallback<PointerDownEvent>(OnNitroPointerDown, TrickleDown.TrickleDown);
                _nitroButton.UnregisterCallback<PointerUpEvent>(OnNitroPointerUp, TrickleDown.TrickleDown);
                _nitroButton.UnregisterCallback<PointerLeaveEvent>(OnNitroPointerLeave);
                _nitroButton.UnregisterCallback<PointerCancelEvent>(OnNitroPointerCancel);
            }
            if (_brakeButton != null)
            {
                _brakeButton.UnregisterCallback<PointerDownEvent>(OnBrakePointerDown, TrickleDown.TrickleDown);
                _brakeButton.UnregisterCallback<PointerUpEvent>(OnBrakePointerUp, TrickleDown.TrickleDown);
                _brakeButton.UnregisterCallback<PointerLeaveEvent>(OnBrakePointerLeave);
                _brakeButton.UnregisterCallback<PointerCancelEvent>(OnBrakePointerCancel);
            }
            if (_shareKarmaButton != null)
            {
                _shareKarmaButton.clicked -= OnShareKarmaClicked;
            }
            if (_raceAgainButton != null)
            {
                _raceAgainButton.clicked -= OnRaceAgainClicked;
            }
            if (_returnMenuButton != null)
            {
                _returnMenuButton.clicked -= OnReturnMenuClicked;
            }

            _isBound = false;
        }

        private void OnRootGeometryChanged(GeometryChangedEvent evt)
        {
            EvaluateOrientation(evt.newRect);
        }

        private void EvaluateOrientation(Rect rect)
        {
            bool portrait = rect.width > 0f && rect.height > 0f
                ? rect.height > rect.width
                : Screen.height > Screen.width;
            SetPortraitLayout(portrait);
        }

        private void OnCalmToggleClicked() => ToggleCalmRequested?.Invoke();
        private void OnCamToggleClicked() => CycleCameraRequested?.Invoke();
        private void OnSignalLeftClicked() => SignalLeftRequested?.Invoke();
        private void OnSignalRightClicked() => SignalRightRequested?.Invoke();
        private void OnShareKarmaClicked() => ShareKarmaRequested?.Invoke();
        private void OnRaceAgainClicked() => RestartRequested?.Invoke();
        private void OnReturnMenuClicked() => MenuRequested?.Invoke();

        private void OnPauseClicked()
        {
            if (_isPaused)
            {
                TriggerResume();
            }
            else
            {
                TriggerPause();
            }
        }

        private void OnNitroPointerDown(PointerDownEvent evt) => TriggerNitro(true);
        private void OnNitroPointerUp(PointerUpEvent evt) => TriggerNitro(false);
        private void OnNitroPointerLeave(PointerLeaveEvent evt) => TriggerNitro(false);
        private void OnNitroPointerCancel(PointerCancelEvent evt) => TriggerNitro(false);

        private void OnBrakePointerDown(PointerDownEvent evt) => TriggerBrake(true);
        private void OnBrakePointerUp(PointerUpEvent evt) => TriggerBrake(false);
        private void OnBrakePointerLeave(PointerLeaveEvent evt) => TriggerBrake(false);
        private void OnBrakePointerCancel(PointerCancelEvent evt) => TriggerBrake(false);

        private void ReleaseHoldInputs()
        {
            TriggerNitro(false);
            TriggerBrake(false);
        }

        private void UpdateSpeedAndGear(float speedMph, bool useMetricSpeed, int gear)
        {
            int displaySpeed = Mathf.Max(0, ProgressionEconomy.DisplaySpeed(speedMph, !useMetricSpeed));
            if (displaySpeed != _lastSpeedDisplay && _speedValueLabel != null)
            {
                _lastSpeedDisplay = displaySpeed;
                _speedValueLabel.text = displaySpeed < MaxCachedSpeed
                    ? _speedStrings[displaySpeed]
                    : displaySpeed.ToString();
            }

            int metricFlag = useMetricSpeed ? 1 : 0;
            if (metricFlag != _lastUseMetric && _speedUnitLabel != null)
            {
                _lastUseMetric = metricFlag;
                _speedUnitLabel.text = useMetricSpeed ? "KM/H" : "MPH";
            }

            int clampedGear = Mathf.Clamp(gear, -1, 8);
            if (clampedGear != _lastGear && _gearLabel != null)
            {
                _lastGear = clampedGear;
                _gearLabel.text = GearStrings[clampedGear + 1];
            }
        }

        private void UpdateBars(float nitroNorm, float healthNorm)
        {
            if (_nitroBarFill != null)
            {
                _nitroBarFill.style.width = Length.Percent(Mathf.Clamp01(nitroNorm) * 100f);
            }

            if (_healthBarFill != null)
            {
                float clampedHealth = Mathf.Clamp01(healthNorm);
                _healthBarFill.style.width = Length.Percent(clampedHealth * 100f);
                _healthBarFill.EnableInClassList("is-low", clampedHealth <= HighwayConstants.DamageSmokeHeavyPct);
            }
        }

        private void UpdateSignalIndicators(SignalDirection activeSignal, bool blinkOn)
        {
            bool leftActive = activeSignal == SignalDirection.Left;
            bool rightActive = activeSignal == SignalDirection.Right;

            _signalLeftButton?.EnableInClassList("is-active", leftActive);
            _signalRightButton?.EnableInClassList("is-active", rightActive);
            _hudBlinkLeft?.EnableInClassList("is-lit", leftActive && blinkOn);
            _hudBlinkRight?.EnableInClassList("is-lit", rightActive && blinkOn);
        }

        private void UpdateHeatAndBust(
            int heatLevel,
            float bustProgress,
            bool isBusting,
            bool isBusted,
            bool isEvaded,
            bool isWrecked,
            bool calmMode)
        {
            int clampedHeat = Mathf.Clamp(heatLevel, 0, 3);
            int calmFlag = calmMode ? 1 : 0;

            if (clampedHeat != _lastHeatLevel || calmFlag != _lastCalmHeat)
            {
                _lastHeatLevel = clampedHeat;
                _lastCalmHeat = calmFlag;

                if (_heatLabel != null)
                {
                    _heatLabel.text = HeatStrings[clampedHeat];
                }

                ApplyHeatPip(_heatPip1, clampedHeat >= 1, calmMode);
                ApplyHeatPip(_heatPip2, clampedHeat >= 2, calmMode);
                ApplyHeatPip(_heatPip3, clampedHeat >= 3, calmMode);
            }

            if (_bustBarFill != null)
            {
                _bustBarFill.style.width = Length.Percent(Mathf.Clamp01(bustProgress) * 100f);
            }

            string bustLabelText;
            bool isDanger;
            if (isWrecked)
            {
                bustLabelText = "WRECKED";
                isDanger = true;
            }
            else if (isBusted)
            {
                bustLabelText = "BUSTED";
                isDanger = true;
            }
            else if (isBusting)
            {
                bustLabelText = "BUSTING";
                isDanger = true;
            }
            else if (isEvaded)
            {
                bustLabelText = "EVADED";
                isDanger = false;
            }
            else if (clampedHeat > 0)
            {
                bustLabelText = "PURSUIT";
                isDanger = clampedHeat >= 2;
            }
            else
            {
                bustLabelText = "CLEAR";
                isDanger = false;
            }

            if (_bustStateLabel != null)
            {
                if (!string.Equals(_lastBustStateText, bustLabelText, StringComparison.Ordinal))
                {
                    _lastBustStateText = bustLabelText;
                    _bustStateLabel.text = bustLabelText;
                }

                _bustStateLabel.EnableInClassList("is-danger", isDanger && !calmMode);
            }
        }

        private static void ApplyHeatPip(VisualElement pip, bool active, bool calmMode)
        {
            if (pip == null)
            {
                return;
            }

            pip.EnableInClassList("is-active", active && !calmMode);
            pip.EnableInClassList("is-active-calm", active && calmMode);
        }

        private void UpdateExitBanner(ExitObjective? exitObjective, int distanceM)
        {
            if (_exitBanner == null)
            {
                return;
            }

            if (!exitObjective.HasValue)
            {
                _exitBanner.AddToClassList("hidden");
                return;
            }

            _exitBanner.RemoveFromClassList("hidden");
            ExitObjective exit = exitObjective.Value;

            if (exit.ExitNumber != _lastExitNumber
                || !string.Equals(exit.ExitName, _lastExitName, StringComparison.Ordinal))
            {
                _lastExitNumber = exit.ExitNumber;
                _lastExitName = exit.ExitName;
                if (_exitTitleLabel != null)
                {
                    string safeName = string.IsNullOrEmpty(exit.ExitName)
                        ? "HIGHWAY RAMP"
                        : exit.ExitName.ToUpperInvariant();
                    _exitTitleLabel.text = $"EXIT {exit.ExitNumber} • {safeName}";
                }
            }

            int clampedDist = Mathf.Max(0, distanceM);
            if (clampedDist != _lastExitDistanceM && _exitDistanceLabel != null)
            {
                _lastExitDistanceM = clampedDist;
                _exitDistanceLabel.text = $"{clampedDist} M";
            }

            int rightFlag = exit.IsRightSide ? 1 : 0;
            if (rightFlag != _lastExitRightSide)
            {
                _lastExitRightSide = rightFlag;
                if (_exitSideLabel != null)
                {
                    _exitSideLabel.text = exit.IsRightSide ? "KEEP RIGHT" : "KEEP LEFT";
                }
                _exitArrowLeft?.EnableInClassList("hidden", exit.IsRightSide);
                _exitArrowRight?.EnableInClassList("hidden", !exit.IsRightSide);
            }
        }

        private void UpdateExitStamp(ExitResultStamp? stampOpt)
        {
            if (_exitStamp == null)
            {
                return;
            }

            if (!stampOpt.HasValue || stampOpt.Value.RemainingSec <= 0f)
            {
                _exitStamp.AddToClassList("hidden");
                return;
            }

            _exitStamp.RemoveFromClassList("hidden");
            ExitResultStamp stamp = stampOpt.Value;

            if (stamp.Quality != _lastStampQuality
                || stamp.CashDelta != _lastStampCash
                || !string.Equals(stamp.ExitName, _lastStampExitName, StringComparison.Ordinal))
            {
                _lastStampQuality = stamp.Quality;
                _lastStampCash = stamp.CashDelta;
                _lastStampExitName = stamp.ExitName;

                Color accentColor = ToUnityColor(stamp.Quality.Accent());
                if (_exitStampTitle != null)
                {
                    _exitStampTitle.text = stamp.Quality.Label();
                    _exitStampTitle.style.color = accentColor;
                }

                _exitStamp.style.borderLeftColor = accentColor;

                if (_exitStampSub != null)
                {
                    string exitLabel = string.IsNullOrEmpty(stamp.ExitName) ? "RAMP" : stamp.ExitName.ToUpperInvariant();
                    string cashText = stamp.CashDelta >= 0
                        ? $"+${stamp.CashDelta}"
                        : $"-${Mathf.Abs(stamp.CashDelta)}";
                    _exitStampSub.text = $"{exitLabel} • {cashText}";
                }
            }
        }

        private void UpdateReactionPip(PettyReactionPip? pipOpt)
        {
            if (_reactionPipSlot == null)
            {
                return;
            }

            if (!pipOpt.HasValue || pipOpt.Value.RemainingSec <= 0f)
            {
                _reactionPipSlot.AddToClassList("hidden");
                return;
            }

            _reactionPipSlot.RemoveFromClassList("hidden");
            PettyReactionPip pip = pipOpt.Value;

            int baitedFlag = pip.IsBaited ? 1 : 0;
            if (pip.AiVehicleId != _lastPipVehicleId
                || baitedFlag != _lastPipBaited
                || !string.Equals(pip.DriverLine, _lastPipLine, StringComparison.Ordinal))
            {
                _lastPipVehicleId = pip.AiVehicleId;
                _lastPipBaited = baitedFlag;
                _lastPipLine = pip.DriverLine;

                _pipAccentBar?.EnableInClassList("is-baited", pip.IsBaited);

                if (_pipCarSwatch != null)
                {
                    _pipCarSwatch.style.backgroundColor = ToUnityColor(pip.CarColor);
                }
                if (_pipBadgeLabel != null)
                {
                    _pipBadgeLabel.text = pip.IsBaited ? "BAITED!" : "PETTY BLOCKER";
                }
                if (_pipDriverLine != null)
                {
                    _pipDriverLine.text = string.IsNullOrEmpty(pip.DriverLine)
                        ? "OH NO YOU DON'T!"
                        : pip.DriverLine;
                }
            }

            if (_pipTimerFill != null)
            {
                float ratio = pip.MaxSec > 0f ? Mathf.Clamp01(pip.RemainingSec / pip.MaxSec) : 0f;
                _pipTimerFill.style.width = Length.Percent(ratio * 100f);
            }
        }

        private void UpdateModeAndDashcam(
            CameraPreset activeCamera,
            bool calmMode,
            bool dashcamBlinkOn,
            string dashcamMeta)
        {
            int camVal = (int)activeCamera;
            if (camVal != _lastCameraPreset && _camToggleButton != null)
            {
                _lastCameraPreset = camVal;
                _camToggleButton.text = FormatCameraLabel(activeCamera);
            }

            int calmVal = calmMode ? 1 : 0;
            if (calmVal != _lastCalmMode)
            {
                _lastCalmMode = calmVal;
                _hudRoot?.EnableInClassList("is-calm", calmMode);
                _calmToggleButton?.EnableInClassList("is-enabled", calmMode);
            }

            if (_dashcamStamp != null)
            {
                bool showDashcam = activeCamera == CameraPreset.LiveCam && !calmMode;
                _dashcamStamp.EnableInClassList("hidden", !showDashcam);

                if (showDashcam)
                {
                    if (_dashcamRecDot != null)
                    {
                        _dashcamRecDot.style.opacity = dashcamBlinkOn ? 1f : 0.28f;
                    }

                    if (_dashcamMetaLabel != null
                        && !string.IsNullOrEmpty(dashcamMeta)
                        && !string.Equals(_lastDashcamMeta, dashcamMeta, StringComparison.Ordinal))
                    {
                        _lastDashcamMeta = dashcamMeta;
                        _dashcamMetaLabel.text = dashcamMeta;
                    }
                }
            }
        }

        private void ResetCaches()
        {
            _lastSpeedDisplay = -1;
            _lastGear = int.MinValue;
            _lastUseMetric = -1;
            _lastHeatLevel = -1;
            _lastCalmHeat = -1;
            _lastBustStateText = null;
            _lastExitNumber = -1;
            _lastExitName = null;
            _lastExitDistanceM = int.MinValue;
            _lastExitRightSide = -1;
            _lastPipVehicleId = int.MinValue;
            _lastPipBaited = -1;
            _lastPipLine = null;
            _lastStampQuality = (MergeQuality)(-1);
            _lastStampExitName = null;
            _lastStampCash = int.MinValue;
            _lastCameraPreset = -1;
            _lastCalmMode = -1;
            _lastDashcamMeta = null;
        }

        private static void EnsureSpeedStringCache()
        {
            if (_speedStrings != null)
            {
                return;
            }

            _speedStrings = new string[MaxCachedSpeed];
            for (int i = 0; i < MaxCachedSpeed; i++)
            {
                _speedStrings[i] = i.ToString();
            }
        }

        private static Color ToUnityColor(RgbaColor c)
        {
            return new Color32(c.R, c.G, c.B, c.A == 0 ? (byte)255 : c.A);
        }

        private static string FormatCameraLabel(CameraPreset preset)
        {
            switch (preset)
            {
                case CameraPreset.DriverPov:
                    return "DRIVER POV";
                case CameraPreset.SpeedCam:
                    return "SPEED CAM";
                case CameraPreset.ArcadeChase:
                    return "ARCADE";
                default:
                    return "LIVE CAM";
            }
        }
    }
}
