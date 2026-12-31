using System;
using SignalTrap.Core;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Four-preset dynamic highway camera rig (<c>LiveCam</c>, <c>DriverPov</c>,
    /// <c>SpeedCam</c>, <c>ArcadeChase</c>) with speed FOV ramp, roll/yaw lag,
    /// expansion-joint cadence shake, lateral G-force head lag, near-miss buffeting,
    /// fake-out slow-mo whip, Comfort/Calm Mode compliance, and mirror RT toggling.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class LiveViewCameraRig : MonoBehaviour
    {
        [Header("Target & Components")]
        [SerializeField] private Camera targetCamera;
        [SerializeField] private Transform targetTransform;
        [SerializeField] private VehicleController targetVehicle;
        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private MirrorRenderTargetController mirrorController;
        [SerializeField] private bool autoUpdate = true;

        [Header("Preset & Comfort")]
        [SerializeField] private CameraPreset activePreset = CameraPreset.LiveCam;
        [SerializeField] private bool comfortModeEnabled;

        [Header("FOV & Speed Dynamics")]
        [SerializeField] private float maxSpeedRefMph = 180f;
        [SerializeField] private float speedFovBoostDeg = 14f;
        [SerializeField] private float nitroFovBoostDeg = 8f;
        [SerializeField] private float fovSmoothSpeed = 6.5f;

        [Header("Lag & Micro-Shake")]
        [SerializeField] private float followSmoothSpeed = 14f;
        [SerializeField] private float maxRollLagDeg = 3.6f;
        [SerializeField] private float maxYawLagDeg = 4.2f;
        [SerializeField] private float maxHeadLagMeters = 0.14f;
        [SerializeField] private float shakeDecaySpeed = 11f;

        private GraphicsTierManager _boundTierManager;
        private Vector3 _currentOffset;
        private float _currentFov = 62f;
        private float _currentRollDeg;
        private float _currentYawLagDeg;
        private float _currentHeadLagX;
        private float _expansionBumpAmp;
        private float _buffetImpulseX;
        private float _buffetRollDeg;
        private float _whipYawDeg;
        private float _whipFovPunch;
        private float _impactShakeAmp;
        private float _shakePhase;
        private bool _hasManualMirrorOverride;
        private bool _manualMirrorEnabled;

        /// <summary>Gets the active camera preset.</summary>
        public CameraPreset ActivePreset => activePreset;

        /// <summary>Gets whether Comfort/Calm Mode camera dampening is currently active.</summary>
        public bool IsComfortModeEffective =>
            comfortModeEnabled || (_boundTierManager != null && _boundTierManager.CalmModeEnabled);

        /// <summary>Gets whether the active preset is interior cockpit/driver POV.</summary>
        public bool IsCockpitOrDashcam => activePreset == CameraPreset.DriverPov;

        /// <summary>Gets the managed <see cref="Camera"/> component.</summary>
        public Camera TargetCamera => targetCamera;

        /// <summary>Raised when the camera preset changes.</summary>
        public event Action<CameraPreset> PresetChanged;

        /// <summary>Raised when comfort mode changes.</summary>
        public event Action<bool> ComfortModeChanged;

        private void Awake()
        {
            if (targetCamera == null)
            {
                targetCamera = GetComponent<Camera>();
                if (targetCamera == null) targetCamera = Camera.main;
            }
            if (targetVehicle == null && targetTransform != null)
            {
                targetVehicle = targetTransform.GetComponent<VehicleController>();
            }
            ApplyPresetDefaultsImmediate();
        }

        private void OnEnable()
        {
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);
            SyncMirrorState();
        }

        private void OnDisable()
        {
            UnbindTierManager();
        }

        private void LateUpdate()
        {
            if (!autoUpdate || targetTransform == null) return;

            float speedMph = targetVehicle != null ? targetVehicle.SpeedMph : 0f;
            float latVel = targetVehicle != null ? targetVehicle.LateralVelocityNorm : 0f;
            float latG = targetVehicle != null ? targetVehicle.LateralAccelMs2 / 9.81f : 0f;
            bool nitro = targetVehicle != null && targetVehicle.IsNitroActive;
            bool braking = targetVehicle != null && targetVehicle.IsBraking;
            float normSteer = Mathf.Clamp(latVel * 0.5f, -1f, 1f);

            StepCamera(Time.unscaledDeltaTime, speedMph, normSteer, latVel, latG, nitro, braking);
        }

        /// <summary>Assigns the tracked vehicle target and optional <see cref="VehicleController"/>.</summary>
        public void SetTarget(Transform target, VehicleController vehicle = null)
        {
            targetTransform = target;
            targetVehicle = vehicle != null ? vehicle : (target != null ? target.GetComponent<VehicleController>() : null);
            ApplyPresetDefaultsImmediate();
        }

        /// <summary>Binds <see cref="GraphicsTierManager"/> so Calm Mode and mirror policy stay synchronized.</summary>
        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager) return;
            UnbindTierManager();
            _boundTierManager = manager;
            if (_boundTierManager != null)
            {
                _boundTierManager.CalmModeChanged += OnCalmModeChanged;
                _boundTierManager.TierChanged += OnTierChanged;
            }
            SyncMirrorState();
        }

        /// <summary>Binds <see cref="MirrorRenderTargetController"/> for automatic cockpit mirror toggling.</summary>
        public void BindMirrorController(MirrorRenderTargetController controller)
        {
            mirrorController = controller;
            SyncMirrorState();
        }

        /// <summary>Selects one of the 4 camera presets and syncs mirror RT state.</summary>
        public void SetPreset(CameraPreset preset)
        {
            if (activePreset == preset)
            {
                SyncMirrorState();
                return;
            }

            activePreset = preset;
            SyncMirrorState();
            PresetChanged?.Invoke(activePreset);
        }

        /// <summary>Cycles through LiveCam -> DriverPov -> SpeedCam -> ArcadeChase.</summary>
        public void CyclePreset()
        {
            CameraPreset next = activePreset switch
            {
                CameraPreset.LiveCam => CameraPreset.DriverPov,
                CameraPreset.DriverPov => CameraPreset.SpeedCam,
                CameraPreset.SpeedCam => CameraPreset.ArcadeChase,
                _ => CameraPreset.LiveCam
            };
            SetPreset(next);
        }

        /// <summary>Enables or disables Comfort/Calm Mode camera dampening.</summary>
        public void SetComfortMode(bool enabled)
        {
            if (comfortModeEnabled == enabled) return;
            comfortModeEnabled = enabled;
            if (enabled)
            {
                _expansionBumpAmp = 0f;
                _buffetImpulseX = 0f;
                _buffetRollDeg = 0f;
                _whipYawDeg = 0f;
                _whipFovPunch = 0f;
                _impactShakeAmp = 0f;
            }
            ComfortModeChanged?.Invoke(IsComfortModeEffective);
        }

        /// <summary>Overrides mirror RT active state manually.</summary>
        public void SetMirrorsEnabledOverride(bool enabled)
        {
            _hasManualMirrorOverride = true;
            _manualMirrorEnabled = enabled;
            SyncMirrorState();
        }

        /// <summary>Clears any manual mirror override and resumes preset/tier policy.</summary>
        public void ClearMirrorsOverride()
        {
            _hasManualMirrorOverride = false;
            SyncMirrorState();
        }

        /// <summary>Triggers a brief road expansion-joint suspension thump.</summary>
        public void TriggerExpansionJointBump(float intensity = 1f)
        {
            if (IsComfortModeEffective) return;
            _expansionBumpAmp = Mathf.Max(_expansionBumpAmp, Mathf.Clamp(intensity, 0.1f, 1.5f) * 0.045f);
        }

        /// <summary>Triggers lateral air buffeting when passing close to traffic at speed.</summary>
        public void TriggerNearMissBuffet(float trafficSideSign, float speedMph)
        {
            if (IsComfortModeEffective) return;
            float scale = Mathf.Clamp01(speedMph / 140f);
            float pushAway = trafficSideSign >= 0f ? -1f : 1f;
            _buffetImpulseX = Mathf.Clamp(_buffetImpulseX + pushAway * 0.16f * scale, -0.28f, 0.28f);
            _buffetRollDeg = Mathf.Clamp(_buffetRollDeg + pushAway * 2.2f * scale, -4.0f, 4.0f);
        }

        /// <summary>Triggers a crisp whip yaw and FOV punch when baiting a petty blocker.</summary>
        public void TriggerFakeOutWhip(SignalDirection baitDirection)
        {
            if (IsComfortModeEffective) return;
            float dir = baitDirection == SignalDirection.Left ? -1f : (baitDirection == SignalDirection.Right ? 1f : 1f);
            _whipYawDeg = dir * 3.8f;
            _whipFovPunch = 5.5f;
        }

        /// <summary>Triggers velocity-scaled collision impact shake.</summary>
        public void TriggerImpactShake(float intensity)
        {
            float clamped = Mathf.Clamp01(intensity);
            float comfortScale = IsComfortModeEffective ? 0.25f : 1.0f;
            _impactShakeAmp = Mathf.Max(_impactShakeAmp, clamped * 0.24f * comfortScale);
        }

        /// <summary>Advances camera placement, FOV ramp, lag, and micro-shake with zero allocations.</summary>
        public void StepCamera(
            float dt,
            float speedMph,
            float normSteer,
            float lateralVelNorm,
            float lateralG,
            bool nitroActive,
            bool braking)
        {
            if (targetTransform == null) return;
            float safeDt = Mathf.Clamp(dt, 0.0001f, 0.05f);
            bool comfort = IsComfortModeEffective;

            GetPresetRigParams(
                activePreset,
                out Vector3 targetOffset,
                out float lookAheadZ,
                out float lookHeightY,
                out float baseFov);

            // Smooth preset offset transition
            float offsetT = 1f - Mathf.Exp(-followSmoothSpeed * safeDt);
            _currentOffset = Vector3.Lerp(_currentOffset, targetOffset, offsetT);

            // Speed FOV ramp + nitro + bait whip punch
            float speedFrac = Mathf.Clamp01(speedMph / Mathf.Max(1f, maxSpeedRefMph));
            float fovScale = comfort ? 0.45f : 1.0f;
            float targetFov = baseFov
                + (speedFrac * speedFovBoostDeg * fovScale)
                + (nitroActive ? nitroFovBoostDeg * fovScale : 0f)
                + (braking ? -2.2f * fovScale : 0f)
                + _whipFovPunch;
            _currentFov = Mathf.Lerp(_currentFov, targetFov, 1f - Mathf.Exp(-fovSmoothSpeed * safeDt));

            if (targetCamera != null)
            {
                targetCamera.fieldOfView = _currentFov;
            }

            // Roll / yaw / lateral G-force head lag
            float lagScale = comfort ? 0.30f : 1.0f;
            float targetRoll = Mathf.Clamp(-normSteer * maxRollLagDeg - lateralVelNorm * 0.7f, -maxRollLagDeg * 1.4f, maxRollLagDeg * 1.4f) * lagScale;
            float targetYawLag = Mathf.Clamp(normSteer * maxYawLagDeg, -maxYawLagDeg, maxYawLagDeg) * lagScale;
            float headLagMult = activePreset == CameraPreset.DriverPov ? 1.0f : 0.45f;
            float targetHeadLagX = Mathf.Clamp(-lateralG * 0.09f, -maxHeadLagMeters, maxHeadLagMeters) * headLagMult * lagScale;

            float lagT = 1f - Mathf.Exp(-10f * safeDt);
            _currentRollDeg = Mathf.Lerp(_currentRollDeg, targetRoll, lagT);
            _currentYawLagDeg = Mathf.Lerp(_currentYawLagDeg, targetYawLag, lagT);
            _currentHeadLagX = Mathf.Lerp(_currentHeadLagX, targetHeadLagX, lagT);

            // Decay impulses
            float decay = Mathf.Exp(-shakeDecaySpeed * safeDt);
            _expansionBumpAmp *= decay;
            _buffetImpulseX *= decay;
            _buffetRollDeg *= decay;
            _whipYawDeg *= decay;
            _whipFovPunch *= decay;
            _impactShakeAmp *= decay;

            _shakePhase += safeDt * 58f;
            float impactX = _impactShakeAmp * Mathf.Sin(_shakePhase);
            float impactY = _impactShakeAmp * 0.75f * Mathf.Cos(_shakePhase * 1.37f);
            float bumpY = -_expansionBumpAmp;

            Vector3 basePos = targetTransform.position;
            Vector3 desiredPos = basePos
                + _currentOffset
                + new Vector3(_currentHeadLagX + _buffetImpulseX + impactX, bumpY + impactY, 0f);
            transform.position = desiredPos;

            Vector3 lookTarget = basePos + new Vector3(0f, lookHeightY, lookAheadZ);
            Quaternion lookRot = Quaternion.LookRotation((lookTarget - desiredPos).normalized, Vector3.up);
            Quaternion lagRot = Quaternion.Euler(0f, _currentYawLagDeg + _whipYawDeg, _currentRollDeg + _buffetRollDeg);
            transform.rotation = lookRot * lagRot;
        }

        private void ApplyPresetDefaultsImmediate()
        {
            GetPresetRigParams(activePreset, out _currentOffset, out _, out _, out _currentFov);
            if (targetCamera != null)
            {
                targetCamera.fieldOfView = _currentFov;
            }
        }

        private void OnCalmModeChanged(bool calmEnabled)
        {
            if (calmEnabled)
            {
                _expansionBumpAmp = 0f;
                _buffetImpulseX = 0f;
                _buffetRollDeg = 0f;
                _whipYawDeg = 0f;
                _whipFovPunch = 0f;
                _impactShakeAmp = 0f;
            }
            ComfortModeChanged?.Invoke(IsComfortModeEffective);
        }

        private void OnTierChanged(QualityTier tier)
        {
            SyncMirrorState();
        }

        private void SyncMirrorState()
        {
            if (mirrorController == null) return;

            if (_hasManualMirrorOverride)
            {
                mirrorController.SetMirrorsActive(_manualMirrorEnabled);
                return;
            }

            bool tierAllowsMirrors = _boundTierManager == null
                || _boundTierManager.ActiveDef == null
                || _boundTierManager.ActiveDef.enableMirrors;

            bool shouldEnable = tierAllowsMirrors && activePreset == CameraPreset.DriverPov;
            mirrorController.SetMirrorsActive(shouldEnable);
        }

        private void UnbindTierManager()
        {
            if (_boundTierManager != null)
            {
                _boundTierManager.CalmModeChanged -= OnCalmModeChanged;
                _boundTierManager.TierChanged -= OnTierChanged;
                _boundTierManager = null;
            }
        }

        private static void GetPresetRigParams(
            CameraPreset preset,
            out Vector3 offset,
            out float lookAheadZ,
            out float lookHeightY,
            out float baseFov)
        {
            switch (preset)
            {
                case CameraPreset.DriverPov:
                    offset = new Vector3(-0.36f, 1.18f, 0.25f);
                    lookAheadZ = 48f;
                    lookHeightY = 1.12f;
                    baseFov = 68f;
                    break;

                case CameraPreset.SpeedCam:
                    offset = new Vector3(0f, 0.68f, 1.55f);
                    lookAheadZ = 65f;
                    lookHeightY = 0.72f;
                    baseFov = 74f;
                    break;

                case CameraPreset.ArcadeChase:
                    offset = new Vector3(0f, 3.05f, -7.8f);
                    lookAheadZ = 22f;
                    lookHeightY = 1.10f;
                    baseFov = 58f;
                    break;

                case CameraPreset.LiveCam:
                default:
                    offset = new Vector3(0f, 2.05f, -6.1f);
                    lookAheadZ = 28f;
                    lookHeightY = 1.02f;
                    baseFov = 64f;
                    break;
            }
        }
    }
}
