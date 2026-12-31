using System;
using SignalTrap.Audio;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Deterministic 4-wheel raycast suspension, Pacejka-style lateral slip, drivetrain RPM/gear,
    /// nitro/heat/damage vehicle simulation driven by <see cref="VehicleDef"/>.
    /// Clamps lateral motion strictly via <see cref="HighwayConstants.ComputePlayerLateralBounds"/>
    /// and feeds rendering/audio drivers null-safely.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class VehicleController : MonoBehaviour
    {
        private const float DefaultTopSpeedMph = 135f;
        private const float DefaultAccelMphPerSec = 58f;
        private const float DefaultMassKg = 1480f;
        private const int DefaultArmor = 100;
        private const int DefaultIdleRpm = 1350;
        private const int DefaultRedlineRpm = 8000;
        private const int ForwardGearCount = 6;

        [Header("Definition")]
        [SerializeField] private VehicleDef vehicleDef;
        [SerializeField] private bool externalSimulation;

        [Header("4-Wheel Suspension")]
        [SerializeField] private LayerMask groundMask = ~0;
        [SerializeField] private float wheelBaseHalf = 1.38f;
        [SerializeField] private float trackHalf = 0.96f;
        [SerializeField] private float restSuspensionLength = 0.42f;
        [SerializeField] private float rayCastOriginHeight = 0.55f;
        [SerializeField] private float springStiffness = 46f;
        [SerializeField] private float damperStrength = 9.5f;
        [SerializeField] private float wheelRadius = 0.34f;
        [SerializeField] private Transform chassisVisual;
        [SerializeField] private Transform[] wheelVisuals = new Transform[4];

        [Header("Pacejka Lateral Grip")]
        [SerializeField] private float pacejkaB = 8.4f;
        [SerializeField] private float pacejkaC = 1.35f;
        [SerializeField] private float pacejkaD = 1.05f;
        [SerializeField] private float pacejkaE = -0.35f;
        [SerializeField] private float maxSteerAngleDeg = 28f;

        [Header("Heat & Nitro")]
        [SerializeField] private float heatGainPerSec = 0.14f;
        [SerializeField] private float heatCoolPerSec = 0.08f;
        [SerializeField] private float nitroDrainPerSec = 0.28f;
        [SerializeField] private float nitroRegenPerSec = 0.03f;

        [Header("Optional Drivers (Null-Safe)")]
        [SerializeField] private VehicleMaterialDriver materialDriver;
        [SerializeField] private ExhaustVfxDriver exhaustVfxDriver;
        [SerializeField] private FmodVehicleAudio fmodVehicleAudio;
        [SerializeField] private ProceduralFallbackAudio fallbackAudio;

        private static readonly Vector3[] LocalWheelMounts = new Vector3[4];
        private readonly float[] _wheelCompressions = new float[4];
        private readonly float[] _prevWheelCompressions = new float[4];
        private readonly bool[] _wheelGrounded = new bool[4];

        private VehicleDefDto _activeDto;
        private bool _isElectric;
        private float _normX;
        private float _worldZ;
        private float _worldY;
        private float _verticalVel;
        private float _lateralVelMs;
        private float _lateralAccelMs2;
        private float _speedMph;
        private float _rpmNorm;
        private int _gear = 1;
        private float _prevThrottle;
        private float _nitro01 = 1f;
        private bool _nitroActive;
        private float _heat01;
        private float _stealthRemainingSec;
        private int _health = DefaultArmor;
        private int _maxHealth = DefaultArmor;
        private float _pitchDeg;
        private float _rollDeg;
        private float _yawVisualDeg;
        private float _wheelSpinDeg;
        private float _trackGripMult = 1f;
        private float _surfaceWetness;
        private float _copHeatMult = 1f;
        private float _grimeAmount;
        private float _underglowIntensity;
        private bool _isInTunnel;
        private bool _isCockpitOrDashcam;
        private bool _braking;
        private bool _blinkerOn;
        private SignalDirection _blinkerDir = SignalDirection.None;
        private float _shiftFlutterCooldown;
        private float _currentSteerAngleDeg;
        private int _groundedWheelCount;
        private bool _initialized;
        private PlayerInputController _cachedInputController;

        /// <summary>Gets the active normalized lateral position inside highway coordinates.</summary>
        public float NormX => _normX;

        /// <summary>Gets world-space forward distance (+Z meters).</summary>
        public float WorldZ => _worldZ;

        /// <summary>Gets world-space chassis height (meters).</summary>
        public float WorldY => _worldY;

        /// <summary>Gets current forward speed in miles per hour.</summary>
        public float SpeedMph => _speedMph;

        /// <summary>Gets normalized lateral velocity (highway-units/sec) for pursuit collision logic.</summary>
        public float LateralVelocityNorm => _lateralVelMs / HighwayConstants.RoadHalfWidth;

        /// <summary>Gets lateral acceleration in m/s² (for camera head-lag).</summary>
        public float LateralAccelMs2 => _lateralAccelMs2;

        /// <summary>Gets normalized engine RPM in [0, 1].</summary>
        public float RpmNormalized => _rpmNorm;

        /// <summary>Gets current forward gear (1..6, or 1 for CVT/EV).</summary>
        public int Gear => _gear;

        /// <summary>Gets normalized nitro tank charge in [0, 1].</summary>
        public float Nitro01 => _nitro01;

        /// <summary>Gets whether nitro boost is actively burning.</summary>
        public bool IsNitroActive => _nitroActive;

        /// <summary>Gets whether brakes are currently engaged.</summary>
        public bool IsBraking => _braking;

        /// <summary>Gets normalized pursuit heat gauge in [0, 1].</summary>
        public float Heat01 => _heat01;

        /// <summary>Gets discrete pursuit heat level (0..3).</summary>
        public int HeatLevel
        {
            get
            {
                if (_stealthRemainingSec > 0f) return 0;
                if (_heat01 >= 0.90f) return 3;
                if (_heat01 >= 0.56f) return 2;
                if (_heat01 >= 0.24f) return 1;
                return 0;
            }
        }

        /// <summary>Gets remaining stealth pill immunity time in seconds.</summary>
        public float StealthRemainingSec => _stealthRemainingSec;

        /// <summary>Gets current vehicle integrity points.</summary>
        public int Health => _health;

        /// <summary>Gets maximum vehicle integrity points.</summary>
        public int MaxHealth => _maxHealth;

        /// <summary>Gets normalized remaining health in [0, 1].</summary>
        public float Health01 => _maxHealth > 0 ? Mathf.Clamp01((float)_health / _maxHealth) : 0f;

        /// <summary>Gets normalized accumulated damage in [0, 1].</summary>
        public float Damage01 => 1f - Health01;

        /// <summary>Gets whether vehicle integrity reached zero.</summary>
        public bool IsWrecked => _health <= 0;

        /// <summary>Gets active chassis pitch angle in degrees.</summary>
        public float PitchDeg => _pitchDeg;

        /// <summary>Gets active chassis roll angle in degrees.</summary>
        public float RollDeg => _rollDeg;

        /// <summary>Gets grounded wheel count (0..4) from raycast suspension.</summary>
        public int GroundedWheelCount => _groundedWheelCount;

        /// <summary>Gets the active <see cref="VehicleDef"/> asset if assigned.</summary>
        public VehicleDef ActiveVehicleDef => vehicleDef;

        /// <summary>Gets the active vehicle DTO snapshot.</summary>
        public VehicleDefDto ActiveVehicleDto => _activeDto;

        /// <summary>Gets whether the active drivetrain is electric.</summary>
        public bool IsElectric => _isElectric;

        /// <summary>Raised when forward gear changes.</summary>
        public event Action<int> GearChanged;

        /// <summary>Raised when health reaches zero.</summary>
        public event Action Wrecked;

        /// <summary>Raised when heat level transitions (0..3).</summary>
        public event Action<int> HeatLevelChanged;

        private void Awake()
        {
            _cachedInputController = GetComponent<PlayerInputController>();
            InitializeIfNeeded();
        }

        private void FixedUpdate()
        {
            if (externalSimulation)
            {
                return;
            }

            PlayerInputSnapshot snapshot = _cachedInputController != null
                ? _cachedInputController.CurrentSnapshot
                : new PlayerInputSnapshot(0f, 0f, false, false, false, false, SignalDirection.None, false, false, false, false, false, false);

            StepPhysics(snapshot, Mathf.Min(Time.fixedDeltaTime, HighwayConstants.MaxClampDt), null);
        }

        /// <summary>Enables or disables external orchestration (set true by <see cref="RaceSessionController"/>).</summary>
        public void SetExternalSimulation(bool enabled)
        {
            externalSimulation = enabled;
        }

        /// <summary>Assigns optional rendering and audio drivers at runtime.</summary>
        public void BindDrivers(
            VehicleMaterialDriver matDriver,
            ExhaustVfxDriver exhaustDriver,
            FmodVehicleAudio fmodAudio,
            ProceduralFallbackAudio procAudio)
        {
            materialDriver = matDriver;
            exhaustVfxDriver = exhaustDriver;
            fmodVehicleAudio = fmodAudio;
            fallbackAudio = procAudio;

            if (fmodVehicleAudio != null && fallbackAudio != null)
            {
                fmodVehicleAudio.SetFallback(fallbackAudio);
            }

            ConfigureAudioForActiveVehicle();
        }

        /// <summary>Applies a <see cref="VehicleDef"/> asset and re-initializes stats and drivers.</summary>
        public void ApplyVehicleDef(VehicleDef def)
        {
            vehicleDef = def;
            if (def != null)
            {
                ApplyVehicleDef(def.ToDto());
            }
            else
            {
                ApplyVehicleDef(BuildFallbackDto());
            }
        }

        /// <summary>Applies a <see cref="VehicleDefDto"/> definition without requiring a ScriptableObject.</summary>
        public void ApplyVehicleDef(VehicleDefDto dto)
        {
            _activeDto = dto ?? BuildFallbackDto();
            _isElectric = IsElectricEngine(_activeDto.engineConfig);
            _maxHealth = Mathf.Max(40, _activeDto.baseArmor > 0 ? _activeDto.baseArmor : DefaultArmor);
            _health = _maxHealth;
            _initialized = true;

            if (materialDriver != null)
            {
                Color primary = UnpackRgb(_activeDto.primaryColorHex);
                materialDriver.ApplyPaint(primary, 0.65f, 0.78f, 0.35f, 0.92f);
            }

            ConfigureAudioForActiveVehicle();
        }

        /// <summary>Resets position, speed, suspension, nitro, heat, and integrity for a new run.</summary>
        public void ResetVehicle(float startNormX, float startZ, float initialSpeedMph = 0f)
        {
            InitializeIfNeeded();

            _normX = Mathf.Clamp(startNormX, HighwayConstants.PlayerMinX, HighwayConstants.PlayerMaxX);
            _worldZ = startZ;
            _worldY = 0f;
            _verticalVel = 0f;
            _lateralVelMs = 0f;
            _lateralAccelMs2 = 0f;
            _speedMph = Mathf.Max(0f, initialSpeedMph);
            _rpmNorm = 0.14f;
            _gear = 1;
            _prevThrottle = 0f;
            _nitro01 = 1f;
            _nitroActive = false;
            _heat01 = 0f;
            _stealthRemainingSec = 0f;
            _health = _maxHealth;
            _pitchDeg = 0f;
            _rollDeg = 0f;
            _yawVisualDeg = 0f;
            _wheelSpinDeg = 0f;
            _braking = false;
            _blinkerDir = SignalDirection.None;
            _blinkerOn = false;
            _shiftFlutterCooldown = 0f;

            for (int i = 0; i < 4; i++)
            {
                _wheelCompressions[i] = 0f;
                _prevWheelCompressions[i] = 0f;
                _wheelGrounded[i] = true;
            }
            _groundedWheelCount = 4;

            SyncWorldTransform();
            PushVisualAndAudioState(0f);
        }

        /// <summary>Configures environment multipliers (track grip, surface wetness, difficulty heat scaling).</summary>
        public void SetEnvironmentParams(float trackGripMult, float surfaceWetness, float copHeatMult)
        {
            _trackGripMult = Mathf.Clamp(trackGripMult, 0.4f, 1.5f);
            _surfaceWetness = Mathf.Clamp01(surfaceWetness);
            _copHeatMult = Mathf.Clamp(copHeatMult, 0.25f, 3.0f);
        }

        /// <summary>Updates cabin/tunnel audio filter context.</summary>
        public void SetAudioContext(bool isCockpitOrDashcam, bool inTunnel)
        {
            _isCockpitOrDashcam = isCockpitOrDashcam;
            _isInTunnel = inTunnel;
        }

        /// <summary>Sets active blinker visual indicators pushed to <see cref="VehicleMaterialDriver"/>.</summary>
        public void SetBlinkerVisual(SignalDirection dir, bool blinkOn)
        {
            _blinkerDir = dir;
            _blinkerOn = blinkOn;
        }

        /// <summary>Sets underglow and grime cosmetic parameters pushed to <see cref="VehicleMaterialDriver"/>.</summary>
        public void SetCosmeticState(float underglowIntensity, float grimeAmount)
        {
            _underglowIntensity = Mathf.Max(0f, underglowIntensity);
            _grimeAmount = Mathf.Clamp01(grimeAmount);
        }

        /// <summary>Refills nitro tank by normalized fraction.</summary>
        public void RefillNitro(float amount01)
        {
            _nitro01 = Mathf.Clamp01(_nitro01 + Mathf.Max(0f, amount01));
        }

        /// <summary>Repairs health by fraction of <see cref="MaxHealth"/>.</summary>
        public void RepairFraction(float fraction)
        {
            if (_health <= 0) return;
            int heal = Mathf.RoundToInt(_maxHealth * Mathf.Clamp01(fraction));
            _health = Mathf.Min(_maxHealth, _health + Mathf.Max(1, heal));
        }

        /// <summary>Activates stealth pill immunity clearing pursuit heat for <paramref name="durationSec"/>.</summary>
        public void ApplyStealthGrace(float durationSec)
        {
            int prevHeat = HeatLevel;
            _stealthRemainingSec = Mathf.Max(_stealthRemainingSec, durationSec);
            _heat01 = 0f;
            if (prevHeat != HeatLevel)
            {
                HeatLevelChanged?.Invoke(HeatLevel);
            }
        }

        /// <summary>Applies damage and fires <see cref="Wrecked"/> if integrity hits zero.</summary>
        public void ApplyDamage(int amount)
        {
            if (amount <= 0 || _health <= 0) return;
            _health = Mathf.Max(0, _health - amount);
            if (_health == 0)
            {
                Wrecked?.Invoke();
            }
        }

        /// <summary>Applies a lateral impact impulse and minor speed reduction.</summary>
        public void ApplyLateralImpulse(float pushSideSign, float lateralImpulseMs, float speedLossMph = 12f)
        {
            float sign = pushSideSign >= 0f ? 1f : -1f;
            _lateralVelMs += sign * Mathf.Abs(lateralImpulseMs);
            _speedMph = Mathf.Max(10f, _speedMph - Mathf.Max(0f, speedLossMph));
        }

        /// <summary>Advances vehicle physics by one fixed timestep <paramref name="dt"/>.</summary>
        public void StepPhysics(PlayerInputSnapshot input, float dt, ExitObjective? exitObjective)
        {
            InitializeIfNeeded();
            float clampedDt = Mathf.Clamp(dt, 0.0001f, HighwayConstants.MaxClampDt);
            _shiftFlutterCooldown = Mathf.Max(0f, _shiftFlutterCooldown - clampedDt);

            if (_stealthRemainingSec > 0f)
            {
                _stealthRemainingSec = Mathf.Max(0f, _stealthRemainingSec - clampedDt);
            }

            float topSpeedBase = _activeDto.baseTopSpeed > 10f ? _activeDto.baseTopSpeed : DefaultTopSpeedMph;
            float baseAccel = _activeDto.baseAccel > 5f ? _activeDto.baseAccel : DefaultAccelMphPerSec;
            float baseHandling = Mathf.Max(0.4f, _activeDto.baseHandling > 0f ? _activeDto.baseHandling : 1.0f);
            float baseGrip = Mathf.Max(0.4f, _activeDto.baseGrip > 0f ? _activeDto.baseGrip : 1.0f);
            float brakeMult = Mathf.Max(0.4f, _activeDto.brakeMult > 0f ? _activeDto.brakeMult : 1.0f);
            float nitroCapacityScale = Mathf.Max(0.5f, _activeDto.baseNitro > 0f ? _activeDto.baseNitro : 1.0f);
            float massKg = Mathf.Max(300f, _activeDto.massKg > 0f ? _activeDto.massKg : DefaultMassKg);

            bool wrecked = IsWrecked;
            float throttle = wrecked ? 0f : Mathf.Clamp01(input.Throttle);
            _braking = wrecked || input.Braking;

            // Nitro tank burn & regeneration
            bool wantsNitro = !wrecked && input.NitroHeld && !_braking && _nitro01 > 0.02f;
            _nitroActive = wantsNitro;
            if (_nitroActive)
            {
                float drainRate = nitroDrainPerSec / nitroCapacityScale;
                _nitro01 = Mathf.Max(0f, _nitro01 - drainRate * clampedDt);
                if (_nitro01 <= 0.001f)
                {
                    _nitroActive = false;
                }
            }
            else if (!wrecked)
            {
                _nitro01 = Mathf.Min(1f, _nitro01 + nitroRegenPerSec * clampedDt);
            }

            // Longitudinal acceleration / drag / braking
            float targetTopSpeed = topSpeedBase + (_nitroActive ? HighwayConstants.NitroTopSpeedBonusMph : 0f);
            if (_braking)
            {
                float decel = (wrecked ? 48f : 72f * brakeMult);
                _speedMph = Mathf.Max(0f, _speedMph - decel * clampedDt);
            }
            else if (throttle > 0.01f)
            {
                float speedRatio = Mathf.Clamp01(_speedMph / Mathf.Max(1f, targetTopSpeed));
                float accelForce = baseAccel * throttle * (1.12f - 0.72f * speedRatio);
                if (_nitroActive)
                {
                    accelForce *= 1.55f;
                }
                _speedMph = Mathf.Min(targetTopSpeed, _speedMph + accelForce * clampedDt);
            }
            else
            {
                float aeroDrag = 14f + (_speedMph * 0.08f);
                _speedMph = Mathf.Max(0f, _speedMph - aeroDrag * clampedDt);
            }

            // Lift-off turbo flutter trigger
            if (!_isElectric && _prevThrottle > 0.65f && throttle < 0.25f && _rpmNorm > 0.55f && _shiftFlutterCooldown <= 0f)
            {
                _shiftFlutterCooldown = 0.6f;
                if (fmodVehicleAudio != null) fmodVehicleAudio.PlayTurboFlutter(_rpmNorm);
                else if (fallbackAudio != null) fallbackAudio.PlayTurboFlutter(_rpmNorm);
            }
            _prevThrottle = throttle;

            // Advance world forward position (+Z)
            float forwardMs = _speedMph * HighwayConstants.MphToMs;
            _worldZ += forwardMs * clampedDt;

            // Pacejka-style lateral slip force model
            float steerInput = wrecked ? 0f : Mathf.Clamp(input.Steer, -1f, 1f);
            _currentSteerAngleDeg = steerInput * maxSteerAngleDeg;

            float wetGripFactor = Mathf.Lerp(1.0f, 0.76f, _surfaceWetness);
            float effectiveGrip = pacejkaD * baseGrip * _trackGripMult * wetGripFactor;
            float speedSteerAuthority = Mathf.Clamp01(0.32f + (_speedMph / 45f));
            float targetLatVelMs = steerInput * (8.8f * baseHandling) * speedSteerAuthority;

            float denomSpeed = Mathf.Max(6f, forwardMs);
            float slipAngle = Mathf.Clamp((targetLatVelMs - _lateralVelMs) / denomSpeed, -0.55f, 0.55f);
            float bAlpha = pacejkaB * slipAngle;
            float pacejkaY = effectiveGrip * Mathf.Sin(pacejkaC * Mathf.Atan(bAlpha - pacejkaE * (bAlpha - Mathf.Atan(bAlpha))));
            float lateralForce = pacejkaY * massKg * 9.81f * 1.45f;

            float prevLatVel = _lateralVelMs;
            _lateralVelMs += (lateralForce / massKg) * clampedDt;
            float latDamp = Mathf.Exp(-(Mathf.Abs(steerInput) < 0.05f ? 11.0f : 6.2f) * wetGripFactor * clampedDt);
            _lateralVelMs *= latDamp;
            _lateralAccelMs2 = (_lateralVelMs - prevLatVel) / clampedDt;

            float prevNormX = _normX;
            _normX += (_lateralVelMs / HighwayConstants.RoadHalfWidth) * clampedDt;

            // Strict deterministic barrier clamp honoring active 5th exit deceleration ramp
            (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(exitObjective, _worldZ);
            if (_normX < minX)
            {
                _normX = minX;
                _lateralVelMs = Mathf.Max(0f, _lateralVelMs * -0.15f);
            }
            else if (_normX > maxX)
            {
                _normX = maxX;
                _lateralVelMs = Mathf.Min(0f, _lateralVelMs * -0.15f);
            }

            // 4-wheel raycast suspension & chassis attitude
            StepSuspension(clampedDt, throttle, targetTopSpeed);

            // Drivetrain gears & RPM
            StepDrivetrain(clampedDt, throttle, topSpeedBase);

            // Pursuit heat gauge
            int prevHeat = HeatLevel;
            if (_stealthRemainingSec <= 0f && !wrecked)
            {
                if (_speedMph > HighwayConstants.HeatSpeedThresholdMph)
                {
                    float overRatio = Mathf.Clamp01((_speedMph - HighwayConstants.HeatSpeedThresholdMph) / 55f);
                    _heat01 = Mathf.Clamp01(_heat01 + heatGainPerSec * (0.45f + overRatio) * _copHeatMult * clampedDt);
                }
                else
                {
                    _heat01 = Mathf.Clamp01(_heat01 - heatCoolPerSec * clampedDt);
                }
            }
            if (HeatLevel != prevHeat)
            {
                HeatLevelChanged?.Invoke(HeatLevel);
            }

            // Visual steer / wheel spin
            float lateralDeltaNorm = (_normX - prevNormX) / clampedDt;
            _yawVisualDeg = Mathf.Lerp(_yawVisualDeg, Mathf.Clamp(lateralDeltaNorm * 14f, -18f, 18f), Mathf.Clamp01(clampedDt * 12f));
            _wheelSpinDeg = Mathf.Repeat(_wheelSpinDeg + (forwardMs / Mathf.Max(0.15f, wheelRadius)) * Mathf.Rad2Deg * clampedDt, 360f);

            SyncWorldTransform();
            PushVisualAndAudioState(throttle);
        }

        private void StepSuspension(float dt, float throttle, float topSpeed)
        {
            LocalWheelMounts[0] = new Vector3(-trackHalf, 0f, wheelBaseHalf);
            LocalWheelMounts[1] = new Vector3(trackHalf, 0f, wheelBaseHalf);
            LocalWheelMounts[2] = new Vector3(-trackHalf, 0f, -wheelBaseHalf);
            LocalWheelMounts[3] = new Vector3(trackHalf, 0f, -wheelBaseHalf);

            float worldX = _normX * HighwayConstants.RoadHalfWidth;
            float totalForce = 0f;
            int grounded = 0;

            for (int i = 0; i < 4; i++)
            {
                _prevWheelCompressions[i] = _wheelCompressions[i];
                Vector3 mountWorld = new Vector3(worldX + LocalWheelMounts[i].x, _worldY + rayCastOriginHeight, _worldZ + LocalWheelMounts[i].z);
                float maxRay = rayCastOriginHeight + restSuspensionLength;

                float hitY = 0f;
                bool hitGround = false;
                if (Physics.Raycast(mountWorld, Vector3.down, out RaycastHit hit, maxRay, groundMask, QueryTriggerInteraction.Ignore))
                {
                    hitY = hit.point.y;
                    hitGround = true;
                }
                else if (mountWorld.y - maxRay <= 0f)
                {
                    // Flat road plane fallback for scenes without road collider geometry
                    hitY = 0f;
                    hitGround = true;
                }

                _wheelGrounded[i] = hitGround;
                if (hitGround)
                {
                    grounded++;
                    float compression = Mathf.Clamp((hitY + restSuspensionLength) - _worldY, -0.15f, 0.35f);
                    float compVel = (compression - _prevWheelCompressions[i]) / dt;
                    _wheelCompressions[i] = compression;
                    totalForce += compression * springStiffness + compVel * damperStrength;
                }
                else
                {
                    _wheelCompressions[i] = Mathf.MoveTowards(_wheelCompressions[i], 0f, dt * 4f);
                }
            }

            _groundedWheelCount = grounded;
            float avgForce = totalForce * 0.25f;
            float accelY = avgForce - 9.81f * 0.12f * (_worldY > 0.02f ? 1f : 0f);
            _verticalVel += accelY * dt;
            _verticalVel *= Mathf.Exp(-7.5f * dt);
            _worldY = Mathf.Clamp(_worldY + _verticalVel * dt, -0.08f, 3.2f);
            if (_worldY < 0f && grounded > 0)
            {
                _worldY = Mathf.Lerp(_worldY, 0f, Mathf.Clamp01(dt * 14f));
                _verticalVel = Mathf.Max(0f, _verticalVel);
            }

            float accelSquat = _braking ? 2.6f : -throttle * (1.4f + (_nitroActive ? 1.5f : 0f)) * (1f - 0.5f * Mathf.Clamp01(_speedMph / Mathf.Max(1f, topSpeed)));
            float suspPitch = ((_wheelCompressions[2] + _wheelCompressions[3]) - (_wheelCompressions[0] + _wheelCompressions[1])) * 12f;
            float suspRoll = ((_wheelCompressions[0] + _wheelCompressions[2]) - (_wheelCompressions[1] + _wheelCompressions[3])) * 14f;
            float latRoll = Mathf.Clamp(-_lateralAccelMs2 * 0.42f, -6.5f, 6.5f);

            _pitchDeg = Mathf.Lerp(_pitchDeg, accelSquat + suspPitch, Mathf.Clamp01(dt * 10f));
            _rollDeg = Mathf.Lerp(_rollDeg, latRoll + suspRoll, Mathf.Clamp01(dt * 10f));
        }

        private void StepDrivetrain(float dt, float throttle, float topSpeedBase)
        {
            float idle = _activeDto.idleRpm > 0 ? _activeDto.idleRpm : DefaultIdleRpm;
            float redline = _activeDto.redlineRpm > idle ? _activeDto.redlineRpm : DefaultRedlineRpm;
            float idleNorm = Mathf.Clamp01(idle / redline);
            float speedFrac = Mathf.Clamp01(_speedMph / Mathf.Max(1f, topSpeedBase));

            int prevGear = _gear;
            float targetRpmNorm;
            if (_isElectric || _activeDto.isCvt)
            {
                _gear = 1;
                targetRpmNorm = Mathf.Lerp(idleNorm, 0.96f, speedFrac * 0.85f + throttle * 0.15f);
            }
            else
            {
                float gearPos = speedFrac * ForwardGearCount;
                _gear = Mathf.Clamp(Mathf.FloorToInt(gearPos) + 1, 1, ForwardGearCount);
                float inGearFrac = Mathf.Clamp01(gearPos - (_gear - 1));
                targetRpmNorm = Mathf.Lerp(Mathf.Max(idleNorm, 0.34f), 0.97f, inGearFrac);
                if (_speedMph < 4f)
                {
                    targetRpmNorm = Mathf.Lerp(idleNorm, 0.48f, throttle);
                }
            }

            _rpmNorm = Mathf.Lerp(_rpmNorm, Mathf.Clamp01(targetRpmNorm), Mathf.Clamp01(dt * 12f));

            if (_gear != prevGear)
            {
                GearChanged?.Invoke(_gear);
                if (_gear > prevGear && !_isElectric)
                {
                    if (fmodVehicleAudio != null) fmodVehicleAudio.PlayShiftBang();
                    else if (fallbackAudio != null) fallbackAudio.PlayShiftPop();
                }
            }
        }

        private void SyncWorldTransform()
        {
            float worldX = _normX * HighwayConstants.RoadHalfWidth;
            transform.position = new Vector3(worldX, _worldY, _worldZ);
            transform.rotation = Quaternion.Euler(0f, _yawVisualDeg, 0f);

            if (chassisVisual != null)
            {
                chassisVisual.localRotation = Quaternion.Euler(_pitchDeg, 0f, _rollDeg);
            }

            if (wheelVisuals != null)
            {
                int count = Mathf.Min(4, wheelVisuals.Length);
                for (int i = 0; i < count; i++)
                {
                    Transform wheel = wheelVisuals[i];
                    if (wheel == null) continue;
                    float steerY = i < 2 ? _currentSteerAngleDeg : 0f;
                    wheel.localRotation = Quaternion.Euler(_wheelSpinDeg, steerY, 0f);
                }
            }
        }

        private void PushVisualAndAudioState(float throttle)
        {
            if (materialDriver != null)
            {
                float brakeHeat = _braking ? 1.0f : 0.12f;
                float drl = 1.0f;
                float blinkL = (_blinkerDir == SignalDirection.Left && _blinkerOn) ? 1.0f : 0f;
                float blinkR = (_blinkerDir == SignalDirection.Right && _blinkerOn) ? 1.0f : 0f;
                materialDriver.UpdateDynamicState(
                    brakeHeat: brakeHeat,
                    drl: drl,
                    blinkLeft: blinkL,
                    blinkRight: blinkR,
                    underglow: _underglowIntensity,
                    grime: _grimeAmount,
                    damage: Damage01);
            }

            if (exhaustVfxDriver != null)
            {
                exhaustVfxDriver.SetThrottleAndNitro(throttle, _nitroActive ? 1f : 0f);
            }

            if (fmodVehicleAudio != null)
            {
                fmodVehicleAudio.UpdateTelemetry(
                    speedMph: _speedMph,
                    rpmNormalized: _rpmNorm,
                    throttleLoad: throttle,
                    gear: _gear,
                    braking: _braking,
                    nitroActive: _nitroActive,
                    isCockpitOrDashcam: _isCockpitOrDashcam,
                    inTunnel: _isInTunnel);
            }
            else if (fallbackAudio != null)
            {
                float timeScale = Time.timeScale > 0.01f ? Time.timeScale : 1f;
                fallbackAudio.UpdateEngineState(
                    active: true,
                    rpmNorm: _rpmNorm,
                    throttleLoad: throttle,
                    speedMph: _speedMph,
                    tireSlip: _braking ? 0.35f : Mathf.Clamp01(Mathf.Abs(_lateralAccelMs2) / 14f),
                    nitroActive: _nitroActive,
                    wetSurface: _surfaceWetness > 0.2f,
                    cabinFilter: _isCockpitOrDashcam,
                    inTunnel: _isInTunnel,
                    timeScale: timeScale);
            }
        }

        private void InitializeIfNeeded()
        {
            if (_initialized) return;
            if (vehicleDef != null)
            {
                ApplyVehicleDef(vehicleDef);
            }
            else
            {
                ApplyVehicleDef(BuildFallbackDto());
            }
        }

        private void ConfigureAudioForActiveVehicle()
        {
            if (fmodVehicleAudio != null)
            {
                fmodVehicleAudio.ConfigureVehicle(_activeDto != null ? _activeDto.engineConfig : string.Empty, _isElectric);
            }
        }

        private static bool IsElectricEngine(string engineConfig)
        {
            if (string.IsNullOrEmpty(engineConfig)) return false;
            return engineConfig.IndexOf("electric", StringComparison.OrdinalIgnoreCase) >= 0
                || engineConfig.IndexOf("ev", StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static VehicleDefDto BuildFallbackDto()
        {
            return new VehicleDefDto
            {
                id = 0,
                name = "APEX GT",
                baseTopSpeed = DefaultTopSpeedMph,
                baseAccel = DefaultAccelMphPerSec,
                baseHandling = 1.0f,
                baseArmor = DefaultArmor,
                baseNitro = 1.0f,
                massKg = DefaultMassKg,
                brakeMult = 1.0f,
                baseGrip = 1.0f,
                idleRpm = DefaultIdleRpm,
                redlineRpm = DefaultRedlineRpm,
                primaryColorHex = 0xE53935u
            };
        }

        private static Color UnpackRgb(uint rgb)
        {
            byte r = (byte)((rgb >> 16) & 0xFFu);
            byte g = (byte)((rgb >> 8) & 0xFFu);
            byte b = (byte)(rgb & 0xFFu);
            return new Color32(r, g, b, 255);
        }
    }
}
