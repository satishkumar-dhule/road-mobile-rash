using System;
using System.Collections.Generic;
using SignalTrap.Audio;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Rendering;
using UnityEngine;
#if INPUT_SYSTEM_ENABLED
using UnityEngine.InputSystem;
using UnityEngine.InputSystem.Controls;
#endif

namespace SignalTrap.Gameplay
{
    [Serializable]
    public struct VehicleKindPrefabEntry
    {
        public string carKind;
        public GameObject prefab;
    }

    /// <summary>
    /// Garage orbit turntable camera and live vehicle customizer.
    /// Swaps preview models strictly by <see cref="VehicleDef.carKind"/> (never <c>id</c>)
    /// and drives live paint, clearcoat, underglow, and exhaust flame previews.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class GarageTurntableController : MonoBehaviour
    {
        [Header("Turntable & Camera")]
        [SerializeField] private Transform turntablePivot;
        [SerializeField] private Camera orbitCamera;
        [SerializeField] private Vector3 lookOffset = new Vector3(0f, 0.72f, 0f);
        [SerializeField] private float defaultYawDeg = 32f;
        [SerializeField] private float defaultPitchDeg = 14f;
        [SerializeField] private float defaultDistance = 5.6f;
        [SerializeField] private float minDistance = 3.6f;
        [SerializeField] private float maxDistance = 8.4f;
        [SerializeField] private float minPitchDeg = 6f;
        [SerializeField] private float maxPitchDeg = 42f;
        [SerializeField] private float dragYawSpeed = 0.28f;
        [SerializeField] private float dragPitchSpeed = 0.18f;
        [SerializeField] private float scrollZoomSpeed = 0.01f;
        [SerializeField] private float idleAutoRotateSpeed = 9f;
        [SerializeField] private float idleResumeDelaySec = 2.0f;

        [Header("Vehicle Prefabs (Strictly Keyed by carKind)")]
        [SerializeField] private VehicleKindPrefabEntry[] vehiclePrefabs;
        [SerializeField] private GameObject fallbackVehiclePrefab;

        [Header("Optional Preview Effects")]
        [SerializeField] private Light underglowLight;
        [SerializeField] private FmodVehicleAudio fmodVehicleAudio;
        [SerializeField] private ProceduralFallbackAudio fallbackAudio;

        private readonly Dictionary<string, GameObject> _prefabsByKind = new Dictionary<string, GameObject>(StringComparer.OrdinalIgnoreCase);
        private readonly Dictionary<string, GameObject> _cachedInstancesByKind = new Dictionary<string, GameObject>(StringComparer.OrdinalIgnoreCase);

        private VehicleDef _activeVehicleDef;
        private string _activeCarKind = string.Empty;
        private GameObject _currentPreviewObject;
        private VehicleMaterialDriver _currentMaterialDriver;
        private ExhaustVfxDriver _currentExhaustDriver;

        private float _yawDeg;
        private float _pitchDeg;
        private float _distance;
        private float _targetYawDeg;
        private float _targetPitchDeg;
        private float _targetDistance;
        private bool _dragging;
        private Vector2 _lastPointerPos;
        private float _lastPinchDist;
        private float _idleTimer;
        private float _revFlameTimer;
        private float _revFlameDuration = 0.85f;
        private float _previewUnderglowIntensity;
        private bool _lookupBuilt;

        /// <summary>Gets the active previewed <see cref="VehicleDef"/>.</summary>
        public VehicleDef ActiveVehicleDef => _activeVehicleDef;

        /// <summary>Gets the normalized <c>carKind</c> key driving the current preview model.</summary>
        public string ActiveCarKind => _activeCarKind;

        /// <summary>Gets the active preview GameObject instance.</summary>
        public GameObject CurrentPreviewObject => _currentPreviewObject;

        /// <summary>Raised whenever the previewed <c>carKind</c> swaps.</summary>
        public event Action<string> PreviewVehicleChanged;

        private void Awake()
        {
            if (turntablePivot == null) turntablePivot = transform;
            if (orbitCamera == null) orbitCamera = Camera.main;

            BuildPrefabLookup();
            ResetCameraOrbit();
        }

        private void Update()
        {
            float dt = Time.unscaledDeltaTime;
            HandleOrbitInput(dt);
            StepCameraOrbit(dt);
            StepRevFlame(dt);
        }

        /// <summary>Swaps the turntable preview strictly by <see cref="VehicleDef.carKind"/>.</summary>
        public void PreviewVehicle(VehicleDef vehicleDef)
        {
            if (vehicleDef == null) return;
            BuildPrefabLookup();

            _activeVehicleDef = vehicleDef;
            string kindKey = NormalizeCarKind(vehicleDef.carKind);
            _activeCarKind = kindKey;

            if (_currentPreviewObject != null)
            {
                _currentPreviewObject.SetActive(false);
            }

            if (!_cachedInstancesByKind.TryGetValue(kindKey, out GameObject instance) || instance == null)
            {
                GameObject prefab = ResolvePrefabForKind(kindKey);
                if (prefab != null)
                {
                    instance = Instantiate(prefab, turntablePivot, false);
                    instance.name = "Preview_" + kindKey;
                }
                else
                {
                    instance = CreateFallbackCarPlaceholder("Preview_" + kindKey);
                    instance.transform.SetParent(turntablePivot, false);
                }
                _cachedInstancesByKind[kindKey] = instance;
            }

            instance.SetActive(true);
            float wScale = vehicleDef.widthScale > 0.2f ? vehicleDef.widthScale : 1f;
            float hScale = vehicleDef.heightScale > 0.2f ? vehicleDef.heightScale : 1f;
            instance.transform.localScale = new Vector3(wScale, hScale, 1f);

            _currentPreviewObject = instance;
            _currentMaterialDriver = instance.GetComponentInChildren<VehicleMaterialDriver>(true);
            _currentExhaustDriver = instance.GetComponentInChildren<ExhaustVfxDriver>(true);

            if (_currentMaterialDriver != null)
            {
                _currentMaterialDriver.ApplyPaint(vehicleDef.primaryColor, 0.65f, 0.80f, 0.35f, 0.94f);
                _currentMaterialDriver.UpdateDynamicState(0.18f, 1.0f, 0f, 0f, _previewUnderglowIntensity, 0f, 0f);
            }

            if (fmodVehicleAudio != null)
            {
                bool isEv = !string.IsNullOrEmpty(vehicleDef.engineConfig)
                    && (vehicleDef.engineConfig.IndexOf("electric", StringComparison.OrdinalIgnoreCase) >= 0
                        || vehicleDef.engineConfig.IndexOf("ev", StringComparison.OrdinalIgnoreCase) >= 0);
                fmodVehicleAudio.ConfigureVehicle(vehicleDef.engineConfig, isEv);
            }

            PreviewVehicleChanged?.Invoke(_activeCarKind);
        }

        /// <summary>Previews a paint finish DTO on the active vehicle's <see cref="VehicleMaterialDriver"/>.</summary>
        public void PreviewPaint(PaintDefDto paint)
        {
            if (paint == null) return;
            Color color = UnpackColorHex(paint.colorHex);
            string finish = paint.finishType ?? "STOCK";

            float metallic = 0.60f;
            float smoothness = 0.80f;
            float flake = 0.30f;
            float clearcoat = 0.88f;
            float clearcoatSmooth = 0.94f;

            if (finish.IndexOf("MATTE", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                metallic = 0.15f;
                smoothness = 0.28f;
                flake = 0.0f;
                clearcoat = 0.10f;
                clearcoatSmooth = 0.30f;
            }
            else if (finish.IndexOf("CHROME", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                metallic = 1.0f;
                smoothness = 0.98f;
                flake = 0.15f;
                clearcoat = 1.0f;
                clearcoatSmooth = 1.0f;
            }
            else if (finish.IndexOf("PEARL", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                metallic = 0.55f;
                smoothness = 0.88f;
                flake = 0.72f;
                clearcoat = 0.95f;
                clearcoatSmooth = 0.98f;
            }
            else if (finish.IndexOf("METALLIC", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                metallic = 0.82f;
                smoothness = 0.84f;
                flake = 0.58f;
                clearcoat = 0.92f;
                clearcoatSmooth = 0.95f;
            }

            PreviewPaint(color, metallic, smoothness, flake, clearcoat, clearcoatSmooth);
        }

        /// <summary>Previews explicit paint and clearcoat values.</summary>
        public void PreviewPaint(
            Color color,
            float metallic,
            float smoothness,
            float flakeStrength,
            float clearcoatStrength,
            float clearcoatSmoothness)
        {
            if (_currentMaterialDriver == null) return;
            _currentMaterialDriver.SetClearcoatStrength(clearcoatStrength);
            _currentMaterialDriver.ApplyPaint(color, metallic, smoothness, flakeStrength, clearcoatSmoothness);
        }

        /// <summary>Previews an underglow cosmetic DTO on the active vehicle.</summary>
        public void PreviewUnderglow(UnderglowDefDto underglow)
        {
            if (underglow == null || string.Equals(underglow.id, "none", StringComparison.OrdinalIgnoreCase))
            {
                _previewUnderglowIntensity = 0f;
                if (underglowLight != null) underglowLight.enabled = false;
            }
            else
            {
                _previewUnderglowIntensity = Mathf.Max(0f, underglow.intensity);
                if (underglowLight != null)
                {
                    underglowLight.enabled = _previewUnderglowIntensity > 0.01f;
                    underglowLight.color = UnpackColorHex(underglow.colorHex);
                    underglowLight.intensity = Mathf.Lerp(0.5f, 3.5f, Mathf.Clamp01(_previewUnderglowIntensity));
                }
            }

            if (_currentMaterialDriver != null)
            {
                _currentMaterialDriver.UpdateDynamicState(0.18f, 1.0f, 0f, 0f, _previewUnderglowIntensity, 0f, 0f);
            }
        }

        /// <summary>Previews a nitro flame cosmetic by triggering an exhaust burst.</summary>
        public void PreviewFlame(NitroFlameDefDto flame)
        {
            _ = flame;
            TriggerRevFlame(0.85f);
        }

        /// <summary>Triggers a rev-flame exhaust preview pulse and optional shift pop sound.</summary>
        public void TriggerRevFlame(float durationSec = 0.85f)
        {
            _revFlameDuration = Mathf.Max(0.15f, durationSec);
            _revFlameTimer = _revFlameDuration;
            if (fmodVehicleAudio != null) fmodVehicleAudio.PlayShiftBang();
            else if (fallbackAudio != null) fallbackAudio.PlayShiftPop();
        }

        /// <summary>Resets turntable orbit angles and zoom distance to default framing.</summary>
        public void ResetCameraOrbit()
        {
            _yawDeg = _targetYawDeg = defaultYawDeg;
            _pitchDeg = _targetPitchDeg = defaultPitchDeg;
            _distance = _targetDistance = defaultDistance;
            _idleTimer = 0f;
            ApplyCameraTransform();
        }

        private void BuildPrefabLookup()
        {
            if (_lookupBuilt) return;
            _lookupBuilt = true;
            _prefabsByKind.Clear();

            if (vehiclePrefabs == null) return;
            for (int i = 0; i < vehiclePrefabs.Length; i++)
            {
                string key = NormalizeCarKind(vehiclePrefabs[i].carKind);
                if (vehiclePrefabs[i].prefab != null && !_prefabsByKind.ContainsKey(key))
                {
                    _prefabsByKind[key] = vehiclePrefabs[i].prefab;
                }
            }
        }

        private GameObject ResolvePrefabForKind(string normalizedCarKind)
        {
            if (_prefabsByKind.TryGetValue(normalizedCarKind, out GameObject exact))
            {
                return exact;
            }
            return fallbackVehiclePrefab;
        }

        private void HandleOrbitInput(float dt)
        {
            bool interacted = false;

#if INPUT_SYSTEM_ENABLED
            Touchscreen touchscreen = Touchscreen.current;
            if (touchscreen != null)
            {
                var touches = touchscreen.touches;
                int pressedCount = 0;
                Vector2 p0 = Vector2.zero;
                Vector2 p1 = Vector2.zero;
                for (int i = 0; i < touches.Count; i++)
                {
                    TouchControl tc = touches[i];
                    if (!tc.press.isPressed) continue;
                    if (pressedCount == 0) p0 = tc.position.ReadValue();
                    else if (pressedCount == 1) p1 = tc.position.ReadValue();
                    pressedCount++;
                }

                if (pressedCount >= 2)
                {
                    float dist = Vector2.Distance(p0, p1);
                    if (_lastPinchDist > 0f)
                    {
                        float delta = dist - _lastPinchDist;
                        _targetDistance = Mathf.Clamp(_targetDistance - delta * 0.008f, minDistance, maxDistance);
                    }
                    _lastPinchDist = dist;
                    _dragging = false;
                    interacted = true;
                }
                else if (pressedCount == 1)
                {
                    _lastPinchDist = 0f;
                    ApplyDragDelta(p0);
                    interacted = true;
                }
                else
                {
                    _lastPinchDist = 0f;
                }
            }

            Mouse mouse = Mouse.current;
            if (!interacted && mouse != null)
            {
                float scroll = mouse.scroll.ReadValue().y;
                if (Mathf.Abs(scroll) > 0.01f)
                {
                    _targetDistance = Mathf.Clamp(_targetDistance - scroll * scrollZoomSpeed, minDistance, maxDistance);
                    interacted = true;
                }

                if (mouse.leftButton.isPressed)
                {
                    ApplyDragDelta(mouse.position.ReadValue());
                    interacted = true;
                }
                else
                {
                    _dragging = false;
                }
            }
#else
            if (UnityEngine.Input.touchCount >= 2)
            {
                UnityEngine.Touch t0 = UnityEngine.Input.GetTouch(0);
                UnityEngine.Touch t1 = UnityEngine.Input.GetTouch(1);
                float dist = Vector2.Distance(t0.position, t1.position);
                if (_lastPinchDist > 0f)
                {
                    float delta = dist - _lastPinchDist;
                    _targetDistance = Mathf.Clamp(_targetDistance - delta * 0.008f, minDistance, maxDistance);
                }
                _lastPinchDist = dist;
                _dragging = false;
                interacted = true;
            }
            else if (UnityEngine.Input.touchCount == 1)
            {
                _lastPinchDist = 0f;
                ApplyDragDelta(UnityEngine.Input.GetTouch(0).position);
                interacted = true;
            }
            else
            {
                _lastPinchDist = 0f;
                float scroll = UnityEngine.Input.mouseScrollDelta.y;
                if (Mathf.Abs(scroll) > 0.01f)
                {
                    _targetDistance = Mathf.Clamp(_targetDistance - scroll * 0.45f, minDistance, maxDistance);
                    interacted = true;
                }

                if (UnityEngine.Input.GetMouseButton(0))
                {
                    ApplyDragDelta(UnityEngine.Input.mousePosition);
                    interacted = true;
                }
                else
                {
                    _dragging = false;
                }
            }
#endif

            if (interacted)
            {
                _idleTimer = 0f;
            }
            else
            {
                _idleTimer += dt;
                if (_idleTimer >= idleResumeDelaySec)
                {
                    _targetYawDeg += idleAutoRotateSpeed * dt;
                }
            }
        }

        private void ApplyDragDelta(Vector2 pointerPos)
        {
            if (!_dragging)
            {
                _dragging = true;
                _lastPointerPos = pointerPos;
                return;
            }

            Vector2 delta = pointerPos - _lastPointerPos;
            _lastPointerPos = pointerPos;
            _targetYawDeg += delta.x * dragYawSpeed;
            _targetPitchDeg = Mathf.Clamp(_targetPitchDeg - delta.y * dragPitchSpeed, minPitchDeg, maxPitchDeg);
        }

        private void StepCameraOrbit(float dt)
        {
            float smooth = 1f - Mathf.Exp(-10f * dt);
            _yawDeg = Mathf.Lerp(_yawDeg, _targetYawDeg, smooth);
            _pitchDeg = Mathf.Lerp(_pitchDeg, _targetPitchDeg, smooth);
            _distance = Mathf.Lerp(_distance, _targetDistance, smooth);
            ApplyCameraTransform();
        }

        private void ApplyCameraTransform()
        {
            if (orbitCamera == null || turntablePivot == null) return;
            Quaternion rot = Quaternion.Euler(_pitchDeg, _yawDeg, 0f);
            Vector3 center = turntablePivot.position + lookOffset;
            Vector3 pos = center + rot * new Vector3(0f, 0f, -_distance);
            orbitCamera.transform.SetPositionAndRotation(pos, rot);
        }

        private void StepRevFlame(float dt)
        {
            if (_revFlameTimer <= 0f) return;
            _revFlameTimer = Mathf.Max(0f, _revFlameTimer - dt);
            float t = _revFlameTimer / _revFlameDuration;
            float pulse = Mathf.Sin(t * Mathf.PI);

            if (_currentExhaustDriver != null)
            {
                _currentExhaustDriver.SetThrottleAndNitro(pulse, pulse);
            }
        }

        private static string NormalizeCarKind(string carKind)
        {
            return string.IsNullOrWhiteSpace(carKind) ? "SEDAN" : carKind.Trim().ToUpperInvariant();
        }

        private static Color UnpackColorHex(ulong argb)
        {
            byte r = (byte)((argb >> 16) & 0xFFul);
            byte g = (byte)((argb >> 8) & 0xFFul);
            byte b = (byte)(argb & 0xFFul);
            return new Color32(r, g, b, 255);
        }

        private static GameObject CreateFallbackCarPlaceholder(string name)
        {
            GameObject root = new GameObject(name);
            GameObject body = GameObject.CreatePrimitive(PrimitiveType.Cube);
            body.name = "Body";
            body.transform.SetParent(root.transform, false);
            body.transform.localScale = new Vector3(1.92f, 1.32f, 4.5f);
            body.transform.localPosition = new Vector3(0f, 0.66f, 0f);
            body.AddComponent<VehicleMaterialDriver>();
            body.AddComponent<ExhaustVfxDriver>();
            return root;
        }
    }
}
