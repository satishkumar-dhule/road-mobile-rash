using System;
using SignalTrap.Core;
using UnityEngine;
using UnityEngine.UIElements;

namespace SignalTrap.UI
{
    public struct DashClusterTelemetry
    {
        public float SpeedMph;
        public bool UseMetricSpeed;
        public float Rpm;
        public float IdleRpm;
        public float RedlineRpm;
        public int Gear;
        public SignalDirection ActiveSignal;
        public bool SignalBlinkOn;
        public bool AbsActive;
        public bool CheckEngineWarning;
        public int HeatLevel;
        public bool IsBusting;
        public float NitroNormalized;
        public float HealthNormalized;
        public bool NitroActive;
        public string DriveModeLabel;
    }

    /// <summary>
    /// UI Toolkit controller for DashCluster.uxml (1024x1024 cockpit RenderTexture).
    /// Renders a live Painter2D tachometer arc via generateVisualContent and uses
    /// cached integer/enum string tables for zero-alloc per-frame updates.
    /// </summary>
    [RequireComponent(typeof(UIDocument))]
    public sealed class DashClusterController : MonoBehaviour
    {
        private const int MaxCachedSpeed = 500;
        private const float ArcStartDeg = 135f;
        private const float ArcSweepDeg = 270f;
        private const float RedlineThreshold = 0.82f;
        private const int TickCount = 9;

        private static readonly string[] GearStrings = { "R", "N", "1", "2", "3", "4", "5", "6", "7", "8" };
        private static readonly Color TrackColor = new Color(1f, 1f, 1f, 0.09f);
        private static readonly Color RedlineZoneColor = new Color(1f, 0.165f, 0.333f, 0.25f);
        private static readonly Color VoltColor = new Color(0.776f, 1f, 0f, 1f);
        private static readonly Color CyanColor = new Color(0f, 0.898f, 1f, 1f);
        private static readonly Color RedColor = new Color(1f, 0.165f, 0.333f, 1f);
        private static readonly Color TickDimColor = new Color(1f, 1f, 1f, 0.28f);
        private static readonly Color TickRedColor = new Color(1f, 0.165f, 0.333f, 0.72f);

        private static string[] _paddedSpeedStrings;

        private UIDocument _document;
        private VisualElement _dashRoot;
        private Label _arrowLeft;
        private Label _arrowRight;
        private Label _iconAbs;
        private Label _iconCheckEngine;
        private Label _iconHeat;
        private VisualElement _tachContainer;
        private VisualElement _tachArcCanvas;
        private Label _rpmLabel;
        private Label _speedValueLabel;
        private Label _speedUnitLabel;
        private Label _gearValueLabel;
        private VisualElement _nitroFill;
        private Label _modeLabel;
        private VisualElement _healthFill;

        private bool _isBound;
        private float _rpmNormalized;
        private float _drawnRpmNorm = -1f;
        private bool _nitroActive;
        private bool _drawnNitroActive;

        // Caches
        private int _lastSpeedDisplay = -1;
        private int _lastUseMetric = -1;
        private int _lastGear = int.MinValue;
        private int _lastQuantizedRpm = -1;
        private int _lastLeftLit = -1;
        private int _lastRightLit = -1;
        private int _lastAbs = -1;
        private int _lastEng = -1;
        private int _lastHeat = -1;
        private int _lastHealthLow = -1;
        private string _lastModeLabel;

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
            UnbindCanvas();
        }

        public void Rebind()
        {
            if (_document == null)
            {
                _document = GetComponent<UIDocument>();
            }

            EnsureSpeedStringCache();
            UnbindCanvas();
            ResetCaches();

            VisualElement root = _document != null ? _document.rootVisualElement : null;
            if (root == null)
            {
                _isBound = false;
                return;
            }

            _dashRoot = root.Q<VisualElement>("dash-root") ?? root;
            _arrowLeft = root.Q<Label>("dash-arrow-left");
            _arrowRight = root.Q<Label>("dash-arrow-right");
            _iconAbs = root.Q<Label>("icon-abs");
            _iconCheckEngine = root.Q<Label>("icon-check-engine");
            _iconHeat = root.Q<Label>("icon-heat");
            _tachContainer = root.Q<VisualElement>("tach-container");
            _tachArcCanvas = root.Q<VisualElement>("tach-arc-canvas");
            _rpmLabel = root.Q<Label>("dash-rpm-label");
            _speedValueLabel = root.Q<Label>("dash-speed-value");
            _speedUnitLabel = root.Q<Label>("dash-speed-unit");
            _gearValueLabel = root.Q<Label>("dash-gear-value");
            _nitroFill = root.Q<VisualElement>("dash-nitro-fill");
            _modeLabel = root.Q<Label>("dash-mode-label");
            _healthFill = root.Q<VisualElement>("dash-health-fill");

            if (_tachArcCanvas != null)
            {
                _tachArcCanvas.generateVisualContent += OnGenerateTachArc;
                _tachArcCanvas.MarkDirtyRepaint();
            }

            _isBound = true;
        }

        public void ApplyTelemetry(in DashClusterTelemetry telemetry)
        {
            if (!_isBound)
            {
                return;
            }

            UpdateSpeedAndGear(telemetry.SpeedMph, telemetry.UseMetricSpeed, telemetry.Gear);
            UpdateRpmAndTach(telemetry.Rpm, telemetry.IdleRpm, telemetry.RedlineRpm, telemetry.NitroActive);
            UpdateBlinkers(telemetry.ActiveSignal, telemetry.SignalBlinkOn);
            UpdateTelltales(
                telemetry.AbsActive,
                telemetry.CheckEngineWarning,
                telemetry.HeatLevel,
                telemetry.IsBusting,
                telemetry.HealthNormalized);
            UpdateBarsAndMode(telemetry.NitroNormalized, telemetry.HealthNormalized, telemetry.DriveModeLabel);
        }

        private void UnbindCanvas()
        {
            if (_tachArcCanvas != null)
            {
                _tachArcCanvas.generateVisualContent -= OnGenerateTachArc;
            }
            _isBound = false;
        }

        private void UpdateSpeedAndGear(float speedMph, bool useMetric, int gear)
        {
            int speedDisplay = Mathf.Max(0, ProgressionEconomy.DisplaySpeed(speedMph, !useMetric));
            if (speedDisplay != _lastSpeedDisplay && _speedValueLabel != null)
            {
                _lastSpeedDisplay = speedDisplay;
                _speedValueLabel.text = speedDisplay < MaxCachedSpeed
                    ? _paddedSpeedStrings[speedDisplay]
                    : speedDisplay.ToString("000");
            }

            int metricFlag = useMetric ? 1 : 0;
            if (metricFlag != _lastUseMetric && _speedUnitLabel != null)
            {
                _lastUseMetric = metricFlag;
                _speedUnitLabel.text = useMetric ? "KM/H" : "MPH";
            }

            int clampedGear = Mathf.Clamp(gear, -1, 8);
            if (clampedGear != _lastGear && _gearValueLabel != null)
            {
                _lastGear = clampedGear;
                _gearValueLabel.text = GearStrings[clampedGear + 1];
            }
        }

        private void UpdateRpmAndTach(float rpm, float idleRpm, float redlineRpm, bool nitroActive)
        {
            float safeRedline = Mathf.Max(1000f, redlineRpm);
            float safeIdle = Mathf.Clamp(idleRpm, 0f, safeRedline * 0.5f);
            float clampedRpm = Mathf.Clamp(rpm, 0f, safeRedline * 1.05f);

            int quantizedRpm = Mathf.RoundToInt(clampedRpm / 25f) * 25;
            if (quantizedRpm != _lastQuantizedRpm && _rpmLabel != null)
            {
                _lastQuantizedRpm = quantizedRpm;
                _rpmLabel.text = $"{quantizedRpm:N0} RPM";
            }

            float denom = Mathf.Max(1f, safeRedline - safeIdle);
            float norm = Mathf.Clamp01((clampedRpm - safeIdle) / denom);
            _rpmNormalized = norm;
            _nitroActive = nitroActive;

            if (_tachArcCanvas != null
                && (Mathf.Abs(norm - _drawnRpmNorm) > 0.002f || nitroActive != _drawnNitroActive))
            {
                _tachArcCanvas.MarkDirtyRepaint();
            }
        }

        private void UpdateBlinkers(SignalDirection activeSignal, bool blinkOn)
        {
            int leftLit = activeSignal == SignalDirection.Left && blinkOn ? 1 : 0;
            if (leftLit != _lastLeftLit && _arrowLeft != null)
            {
                _lastLeftLit = leftLit;
                _arrowLeft.EnableInClassList("is-lit", leftLit == 1);
            }

            int rightLit = activeSignal == SignalDirection.Right && blinkOn ? 1 : 0;
            if (rightLit != _lastRightLit && _arrowRight != null)
            {
                _lastRightLit = rightLit;
                _arrowRight.EnableInClassList("is-lit", rightLit == 1);
            }
        }

        private void UpdateTelltales(
            bool absActive,
            bool checkEngine,
            int heatLevel,
            bool isBusting,
            float healthNormalized)
        {
            int absFlag = absActive ? 1 : 0;
            if (absFlag != _lastAbs && _iconAbs != null)
            {
                _lastAbs = absFlag;
                _iconAbs.EnableInClassList("is-warn-amber", absActive);
            }

            int engState = (healthNormalized <= HighwayConstants.DamageSmokeHeavyPct)
                ? 2
                : ((checkEngine || healthNormalized <= HighwayConstants.DamageSmokeLightPct) ? 1 : 0);
            if (engState != _lastEng && _iconCheckEngine != null)
            {
                _lastEng = engState;
                _iconCheckEngine.EnableInClassList("is-warn-amber", engState == 1);
                _iconCheckEngine.EnableInClassList("is-warn-red", engState == 2);
            }

            int heatState = (isBusting || heatLevel >= 2) ? 2 : (heatLevel == 1 ? 1 : 0);
            if (heatState != _lastHeat && _iconHeat != null)
            {
                _lastHeat = heatState;
                _iconHeat.EnableInClassList("is-warn-amber", heatState == 1);
                _iconHeat.EnableInClassList("is-warn-red", heatState == 2);
            }
        }

        private void UpdateBarsAndMode(float nitroNormalized, float healthNormalized, string driveModeLabel)
        {
            if (_nitroFill != null)
            {
                _nitroFill.style.width = Length.Percent(Mathf.Clamp01(nitroNormalized) * 100f);
            }

            if (_healthFill != null)
            {
                float clampedHealth = Mathf.Clamp01(healthNormalized);
                _healthFill.style.width = Length.Percent(clampedHealth * 100f);

                int lowFlag = clampedHealth <= HighwayConstants.DamageSmokeHeavyPct ? 1 : 0;
                if (lowFlag != _lastHealthLow)
                {
                    _lastHealthLow = lowFlag;
                    _healthFill.EnableInClassList("dash-fill-red", lowFlag == 1);
                    _healthFill.EnableInClassList("dash-fill-volt", lowFlag == 0);
                }
            }

            if (_modeLabel != null)
            {
                string mode = string.IsNullOrEmpty(driveModeLabel) ? "SPORT +" : driveModeLabel;
                if (!string.Equals(_lastModeLabel, mode, StringComparison.Ordinal))
                {
                    _lastModeLabel = mode;
                    _modeLabel.text = mode;
                }
            }
        }

        private void OnGenerateTachArc(MeshGenerationContext mgc)
        {
            Rect rect = mgc.visualElement.contentRect;
            if (rect.width <= 4f || rect.height <= 4f)
            {
                return;
            }

            _drawnRpmNorm = _rpmNormalized;
            _drawnNitroActive = _nitroActive;

            Painter2D painter = mgc.painter2D;
            Vector2 center = new Vector2(rect.width * 0.5f, rect.height * 0.52f);
            float radius = Mathf.Min(rect.width, rect.height) * 0.44f;

            // 1. Background track arc
            painter.lineWidth = 22f;
            painter.lineCap = LineCap.Butt;
            painter.strokeColor = TrackColor;
            painter.BeginPath();
            painter.Arc(center, radius, Angle.Degrees(ArcStartDeg), Angle.Degrees(ArcStartDeg + ArcSweepDeg), ArcDirection.Clockwise);
            painter.Stroke();

            // 2. Redline zone accent
            float redlineStartDeg = ArcStartDeg + ArcSweepDeg * RedlineThreshold;
            painter.strokeColor = RedlineZoneColor;
            painter.BeginPath();
            painter.Arc(center, radius, Angle.Degrees(redlineStartDeg), Angle.Degrees(ArcStartDeg + ArcSweepDeg), ArcDirection.Clockwise);
            painter.Stroke();

            // 3. Active RPM sweep
            if (_rpmNormalized > 0.005f)
            {
                float activeEndDeg = ArcStartDeg + ArcSweepDeg * _rpmNormalized;
                painter.strokeColor = _nitroActive
                    ? CyanColor
                    : (_rpmNormalized >= RedlineThreshold ? RedColor : VoltColor);
                painter.BeginPath();
                painter.Arc(center, radius, Angle.Degrees(ArcStartDeg), Angle.Degrees(activeEndDeg), ArcDirection.Clockwise);
                painter.Stroke();
            }

            // 4. Radial tick marks
            painter.lineWidth = 3f;
            float innerR = radius - 18f;
            float outerR = radius + 16f;
            for (int i = 0; i < TickCount; i++)
            {
                float t = i / (float)(TickCount - 1);
                float rad = (ArcStartDeg + ArcSweepDeg * t) * Mathf.Deg2Rad;
                float cos = Mathf.Cos(rad);
                float sin = Mathf.Sin(rad);

                painter.strokeColor = t >= RedlineThreshold ? TickRedColor : TickDimColor;
                painter.BeginPath();
                painter.MoveTo(new Vector2(center.x + cos * innerR, center.y + sin * innerR));
                painter.LineTo(new Vector2(center.x + cos * outerR, center.y + sin * outerR));
                painter.Stroke();
            }
        }

        private void ResetCaches()
        {
            _lastSpeedDisplay = -1;
            _lastUseMetric = -1;
            _lastGear = int.MinValue;
            _lastQuantizedRpm = -1;
            _lastLeftLit = -1;
            _lastRightLit = -1;
            _lastAbs = -1;
            _lastEng = -1;
            _lastHeat = -1;
            _lastHealthLow = -1;
            _lastModeLabel = null;
            _drawnRpmNorm = -1f;
        }

        private static void EnsureSpeedStringCache()
        {
            if (_paddedSpeedStrings != null)
            {
                return;
            }

            _paddedSpeedStrings = new string[MaxCachedSpeed];
            for (int i = 0; i < MaxCachedSpeed; i++)
            {
                _paddedSpeedStrings[i] = i.ToString("000");
            }
        }
    }
}
