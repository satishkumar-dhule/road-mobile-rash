using System;
using SignalTrap.Core;
using UnityEngine;
#if INPUT_SYSTEM_ENABLED
using UnityEngine.InputSystem;
using UnityEngine.InputSystem.Controls;
#endif

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Immutable zero-GC per-frame snapshot of player driving and Signal Trap controls.
    /// </summary>
    public readonly struct PlayerInputSnapshot
    {
        public readonly float Steer;
        public readonly float Throttle;
        public readonly bool Braking;
        public readonly bool NitroHeld;
        public readonly bool HornPressed;
        public readonly bool HighBeamHeld;
        public readonly SignalDirection ActiveSignal;
        public readonly bool SignalJustToggled;
        public readonly bool SignalJustCancelled;
        public readonly bool FakeSignalDoublePump;
        public readonly bool CameraCyclePressed;
        public readonly bool PausePressed;
        public readonly bool IsPortrait;

        public PlayerInputSnapshot(
            float steer,
            float throttle,
            bool braking,
            bool nitroHeld,
            bool hornPressed,
            bool highBeamHeld,
            SignalDirection activeSignal,
            bool signalJustToggled,
            bool signalJustCancelled,
            bool fakeSignalDoublePump,
            bool cameraCyclePressed,
            bool pausePressed,
            bool isPortrait)
        {
            Steer = steer;
            Throttle = throttle;
            Braking = braking;
            NitroHeld = nitroHeld;
            HornPressed = hornPressed;
            HighBeamHeld = highBeamHeld;
            ActiveSignal = activeSignal;
            SignalJustToggled = signalJustToggled;
            SignalJustCancelled = signalJustCancelled;
            FakeSignalDoublePump = fakeSignalDoublePump;
            CameraCyclePressed = cameraCyclePressed;
            PausePressed = pausePressed;
            IsPortrait = isPortrait;
        }
    }

    /// <summary>
    /// Unified Unity Input System (<c>INPUT_SYSTEM_ENABLED</c>) and legacy fallback input handler.
    /// Supports landscape and portrait one-thumb drag steering, turn-signal taps, double-pump
    /// fake-out detection, horn/high-beam, nitro hold/swipe, brake, camera cycle, and pause.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class PlayerInputController : MonoBehaviour
    {
        [Header("Steering")]
        [SerializeField, Range(0.05f, 0.50f)] private float landscapeDragSpanNorm = 0.22f;
        [SerializeField, Range(0.05f, 0.60f)] private float portraitDragSpanNorm = 0.34f;
        [SerializeField, Range(0f, 0.25f)] private float steerDeadzone = 0.03f;
        [SerializeField, Range(1f, 30f)] private float steerSmoothing = 14f;
        [SerializeField] private bool autoThrottle = true;

        [Header("Gestures & Signal Timing")]
        [SerializeField, Range(0.04f, 0.35f)] private float nitroSwipeUpNorm = 0.11f;
        [SerializeField, Range(0.04f, 0.35f)] private float brakeSwipeDownNorm = 0.12f;
        [SerializeField, Range(0.15f, 0.90f)] private float doublePumpWindowSec = 0.45f;

        private PlayerInputSnapshot _currentSnapshot;
        private SignalDirection _activeSignal = SignalDirection.None;
        private SignalDirection _lastTapDirection = SignalDirection.None;
        private float _lastTapTime = -10f;
        private float _lastCancelTime = -10f;

        private bool _touchDragging;
        private int _activePointerId = -1;
        private Vector2 _dragOriginPx;
        private Vector2 _dragCurrentPx;
        private float _smoothedSteer;
        private bool _swipeNitroActive;
        private bool _swipeBrakeActive;

        // UI / external overrides (zero-GC)
        private bool _hasExternalSteer;
        private float _externalSteer;
        private bool _hasExternalThrottle;
        private float _externalThrottle;
        private bool _uiBrakeHeld;
        private bool _uiNitroHeld;
        private bool _uiHighBeamHeld;

        // One-shot frame latches queued from UI buttons or input actions
        private bool _pendingHorn;
        private bool _pendingCameraCycle;
        private bool _pendingPause;
        private bool _pendingSignalToggled;
        private bool _pendingSignalCancelled;
        private bool _pendingFakeDoublePump;
        private bool _lastNitroEffective;
        private bool _lastHighBeamEffective;

        /// <summary>Gets the most recently sampled input frame snapshot.</summary>
        public PlayerInputSnapshot CurrentSnapshot => _currentSnapshot;

        /// <summary>Gets the active turn signal direction.</summary>
        public SignalDirection ActiveSignal => _activeSignal;

        /// <summary>Gets whether the current viewport is portrait orientation.</summary>
        public bool IsPortrait => Screen.height > Screen.width;

        /// <summary>Gets whether high-beam flash is currently held.</summary>
        public bool HighBeamHeld => _lastHighBeamEffective;

        /// <summary>Raised when left or right blinker is engaged.</summary>
        public event Action<SignalDirection> BlinkerTapped;

        /// <summary>Raised when the active blinker is cancelled.</summary>
        public event Action BlinkerCancelled;

        /// <summary>Raised on rapid double-pump fake signal input.</summary>
        public event Action<SignalDirection> FakeSignalDoublePump;

        /// <summary>Raised when horn is triggered.</summary>
        public event Action HornTriggered;

        /// <summary>Raised when high-beam state changes.</summary>
        public event Action<bool> HighBeamChanged;

        /// <summary>Raised when nitro hold/swipe state changes.</summary>
        public event Action<bool> NitroChanged;

        /// <summary>Raised when camera cycle is requested.</summary>
        public event Action CameraCycleRequested;

        /// <summary>Raised when pause toggle is requested.</summary>
        public event Action PauseRequested;

        private void Update()
        {
            SampleInput(Time.unscaledDeltaTime);
        }

        /// <summary>Samples all active input devices and refreshes <see cref="CurrentSnapshot"/>.</summary>
        public PlayerInputSnapshot SampleInput(float unscaledDt)
        {
            bool isPortrait = IsPortrait;
            float dt = Mathf.Clamp(unscaledDt, 0.001f, 0.1f);

            float rawSteer = 0f;
            float rawThrottle = autoThrottle ? 1f : 0f;
            bool keyBrake = false;
            bool keyNitro = false;
            bool keyHighBeam = false;
            bool hornThisFrame = _pendingHorn;
            bool cameraThisFrame = _pendingCameraCycle;
            bool pauseThisFrame = _pendingPause;
            bool signalToggled = _pendingSignalToggled;
            bool signalCancelled = _pendingSignalCancelled;
            bool fakePump = _pendingFakeDoublePump;

            _pendingHorn = false;
            _pendingCameraCycle = false;
            _pendingPause = false;
            _pendingSignalToggled = false;
            _pendingSignalCancelled = false;
            _pendingFakeDoublePump = false;

            float deviceSteer = ReadDevices(
                ref rawThrottle,
                ref keyBrake,
                ref keyNitro,
                ref keyHighBeam,
                ref hornThisFrame,
                ref cameraThisFrame,
                ref pauseThisFrame,
                ref signalToggled,
                ref signalCancelled,
                ref fakePump);

            rawSteer = _hasExternalSteer ? _externalSteer : deviceSteer;
            if (_hasExternalThrottle)
            {
                rawThrottle = _externalThrottle;
            }

            float absSteer = Mathf.Abs(rawSteer);
            if (absSteer < steerDeadzone)
            {
                rawSteer = 0f;
            }
            else
            {
                rawSteer = Mathf.Sign(rawSteer) * Mathf.Clamp01((absSteer - steerDeadzone) / (1f - steerDeadzone));
            }

            float smoothFactor = 1f - Mathf.Exp(-steerSmoothing * dt);
            _smoothedSteer = Mathf.Lerp(_smoothedSteer, rawSteer, smoothFactor);

            bool effectiveBrake = keyBrake || _uiBrakeHeld || _swipeBrakeActive;
            bool effectiveNitro = (keyNitro || _uiNitroHeld || _swipeNitroActive) && !effectiveBrake;
            bool effectiveHighBeam = keyHighBeam || _uiHighBeamHeld;
            float effectiveThrottle = effectiveBrake ? 0f : Mathf.Clamp01(rawThrottle);

            if (effectiveNitro != _lastNitroEffective)
            {
                _lastNitroEffective = effectiveNitro;
                NitroChanged?.Invoke(effectiveNitro);
            }

            if (effectiveHighBeam != _lastHighBeamEffective)
            {
                _lastHighBeamEffective = effectiveHighBeam;
                HighBeamChanged?.Invoke(effectiveHighBeam);
            }

            if (hornThisFrame) HornTriggered?.Invoke();
            if (cameraThisFrame) CameraCycleRequested?.Invoke();
            if (pauseThisFrame) PauseRequested?.Invoke();

            _currentSnapshot = new PlayerInputSnapshot(
                steer: _smoothedSteer,
                throttle: effectiveThrottle,
                braking: effectiveBrake,
                nitroHeld: effectiveNitro,
                hornPressed: hornThisFrame,
                highBeamHeld: effectiveHighBeam,
                activeSignal: _activeSignal,
                signalJustToggled: signalToggled,
                signalJustCancelled: signalCancelled,
                fakeSignalDoublePump: fakePump,
                cameraCyclePressed: cameraThisFrame,
                pausePressed: pauseThisFrame,
                isPortrait: isPortrait);

            return _currentSnapshot;
        }

        /// <summary>Toggles left turn signal (or double-pumps fake-out if tapped again rapidly).</summary>
        public void TriggerBlinkerLeft()
        {
            HandleBlinkerTap(
                SignalDirection.Left,
                ref _pendingSignalToggled,
                ref _pendingSignalCancelled,
                ref _pendingFakeDoublePump);
        }

        /// <summary>Toggles right turn signal (or double-pumps fake-out if tapped again rapidly).</summary>
        public void TriggerBlinkerRight()
        {
            HandleBlinkerTap(
                SignalDirection.Right,
                ref _pendingSignalToggled,
                ref _pendingSignalCancelled,
                ref _pendingFakeDoublePump);
        }

        /// <summary>Cancels the active turn signal explicitly.</summary>
        public void CancelBlinker()
        {
            if (_activeSignal == SignalDirection.None)
            {
                return;
            }

            _activeSignal = SignalDirection.None;
            _lastCancelTime = Time.unscaledTime;
            _pendingSignalCancelled = true;
            BlinkerCancelled?.Invoke();
        }

        /// <summary>Forces active turn signal state without triggering double-pump events.</summary>
        public void SetActiveSignalSilent(SignalDirection direction)
        {
            _activeSignal = direction;
        }

        /// <summary>Triggers horn / flash-alert pulse from UI.</summary>
        public void TriggerHorn() => _pendingHorn = true;

        /// <summary>Sets high-beam flash state from UI hold button.</summary>
        public void SetHighBeamHeld(bool held) => _uiHighBeamHeld = held;

        /// <summary>Sets brake hold state from UI pedal button.</summary>
        public void SetBrakeHeld(bool held) => _uiBrakeHeld = held;

        /// <summary>Sets nitro hold state from UI boost button.</summary>
        public void SetNitroHeld(bool held) => _uiNitroHeld = held;

        /// <summary>Requests camera preset cycle from UI.</summary>
        public void TriggerCameraCycle() => _pendingCameraCycle = true;

        /// <summary>Requests pause toggle from UI.</summary>
        public void TriggerPauseToggle() => _pendingPause = true;

        /// <summary>Sets an external normalized steering override (e.g., slider or automated test).</summary>
        public void SetSteerOverride(float steerNormalized)
        {
            _hasExternalSteer = true;
            _externalSteer = Mathf.Clamp(steerNormalized, -1f, 1f);
        }

        /// <summary>Clears any external steering override.</summary>
        public void ClearSteerOverride()
        {
            _hasExternalSteer = false;
            _externalSteer = 0f;
        }

        /// <summary>Sets an external throttle override in [0, 1].</summary>
        public void SetThrottleOverride(float throttle01)
        {
            _hasExternalThrottle = true;
            _externalThrottle = Mathf.Clamp01(throttle01);
        }

        /// <summary>Clears any external throttle override.</summary>
        public void ClearThrottleOverride()
        {
            _hasExternalThrottle = false;
            _externalThrottle = 0f;
        }

        /// <summary>Resets latched buttons, drag tracking, and blinker state.</summary>
        public void ResetInputState()
        {
            _activeSignal = SignalDirection.None;
            _lastTapDirection = SignalDirection.None;
            _lastTapTime = -10f;
            _lastCancelTime = -10f;
            _touchDragging = false;
            _activePointerId = -1;
            _smoothedSteer = 0f;
            _swipeNitroActive = false;
            _swipeBrakeActive = false;
            _uiBrakeHeld = false;
            _uiNitroHeld = false;
            _uiHighBeamHeld = false;
            _pendingHorn = false;
            _pendingCameraCycle = false;
            _pendingPause = false;
            _pendingSignalToggled = false;
            _pendingSignalCancelled = false;
            _pendingFakeDoublePump = false;
            _lastNitroEffective = false;
            _lastHighBeamEffective = false;
            _currentSnapshot = default;
        }

        private void HandleBlinkerTap(
            SignalDirection direction,
            ref bool signalToggled,
            ref bool signalCancelled,
            ref bool fakePump)
        {
            if (direction == SignalDirection.None)
            {
                return;
            }

            float now = Time.unscaledTime;
            if (_activeSignal == direction)
            {
                _activeSignal = SignalDirection.None;
                _lastCancelTime = now;
                signalCancelled = true;
                BlinkerCancelled?.Invoke();

                if ((now - _lastTapTime) <= doublePumpWindowSec && _lastTapDirection == direction)
                {
                    fakePump = true;
                    FakeSignalDoublePump?.Invoke(direction);
                }
            }
            else
            {
                bool rapidRetap = (now - _lastCancelTime) <= doublePumpWindowSec;
                _activeSignal = direction;
                signalToggled = true;
                BlinkerTapped?.Invoke(direction);

                if (rapidRetap)
                {
                    fakePump = true;
                    FakeSignalDoublePump?.Invoke(direction);
                }
            }

            _lastTapDirection = direction;
            _lastTapTime = now;
        }

        private float ReadDevices(
            ref float throttle,
            ref bool braking,
            ref bool nitro,
            ref bool highBeam,
            ref bool horn,
            ref bool cameraCycle,
            ref bool pause,
            ref bool signalToggled,
            ref bool signalCancelled,
            ref bool fakePump)
        {
            float steer = 0f;

#if INPUT_SYSTEM_ENABLED
            Keyboard kb = Keyboard.current;
            if (kb != null)
            {
                if (kb.aKey.isPressed || kb.leftArrowKey.isPressed) steer -= 1f;
                if (kb.dKey.isPressed || kb.rightArrowKey.isPressed) steer += 1f;
                if (kb.wKey.isPressed || kb.upArrowKey.isPressed) throttle = 1f;
                if (kb.sKey.isPressed || kb.downArrowKey.isPressed) braking = true;
                if (kb.leftShiftKey.isPressed || kb.rightShiftKey.isPressed || kb.spaceKey.isPressed) nitro = true;
                if (kb.lKey.isPressed || kb.fKey.isPressed) highBeam = true;
                if (kb.hKey.wasPressedThisFrame) horn = true;
                if (kb.cKey.wasPressedThisFrame) cameraCycle = true;
                if (kb.escapeKey.wasPressedThisFrame || kb.pKey.wasPressedThisFrame) pause = true;
                if (kb.qKey.wasPressedThisFrame || kb.zKey.wasPressedThisFrame)
                {
                    HandleBlinkerTap(SignalDirection.Left, ref signalToggled, ref signalCancelled, ref fakePump);
                }
                if (kb.eKey.wasPressedThisFrame || kb.xKey.wasPressedThisFrame)
                {
                    HandleBlinkerTap(SignalDirection.Right, ref signalToggled, ref signalCancelled, ref fakePump);
                }
            }

            float dragSteer = ReadTouchOrPointerNewInputSystem();
            if (Mathf.Abs(dragSteer) > Mathf.Abs(steer))
            {
                steer = dragSteer;
            }
#else
            if (UnityEngine.Input.GetKey(KeyCode.A) || UnityEngine.Input.GetKey(KeyCode.LeftArrow)) steer -= 1f;
            if (UnityEngine.Input.GetKey(KeyCode.D) || UnityEngine.Input.GetKey(KeyCode.RightArrow)) steer += 1f;
            if (UnityEngine.Input.GetKey(KeyCode.W) || UnityEngine.Input.GetKey(KeyCode.UpArrow)) throttle = 1f;
            if (UnityEngine.Input.GetKey(KeyCode.S) || UnityEngine.Input.GetKey(KeyCode.DownArrow)) braking = true;
            if (UnityEngine.Input.GetKey(KeyCode.LeftShift) || UnityEngine.Input.GetKey(KeyCode.RightShift) || UnityEngine.Input.GetKey(KeyCode.Space)) nitro = true;
            if (UnityEngine.Input.GetKey(KeyCode.L) || UnityEngine.Input.GetKey(KeyCode.F)) highBeam = true;
            if (UnityEngine.Input.GetKeyDown(KeyCode.H)) horn = true;
            if (UnityEngine.Input.GetKeyDown(KeyCode.C)) cameraCycle = true;
            if (UnityEngine.Input.GetKeyDown(KeyCode.Escape) || UnityEngine.Input.GetKeyDown(KeyCode.P)) pause = true;
            if (UnityEngine.Input.GetKeyDown(KeyCode.Q) || UnityEngine.Input.GetKeyDown(KeyCode.Z))
            {
                HandleBlinkerTap(SignalDirection.Left, ref signalToggled, ref signalCancelled, ref fakePump);
            }
            if (UnityEngine.Input.GetKeyDown(KeyCode.E) || UnityEngine.Input.GetKeyDown(KeyCode.X))
            {
                HandleBlinkerTap(SignalDirection.Right, ref signalToggled, ref signalCancelled, ref fakePump);
            }

            float dragSteer = ReadTouchOrMouseLegacy();
            if (Mathf.Abs(dragSteer) > Mathf.Abs(steer))
            {
                steer = dragSteer;
            }
#endif

            return Mathf.Clamp(steer, -1f, 1f);
        }

#if INPUT_SYSTEM_ENABLED
        private float ReadTouchOrPointerNewInputSystem()
        {
            Touchscreen touchscreen = Touchscreen.current;
            if (touchscreen != null)
            {
                var touches = touchscreen.touches;
                int count = touches.Count;

                if (_touchDragging && _activePointerId >= 0)
                {
                    for (int i = 0; i < count; i++)
                    {
                        TouchControl tc = touches[i];
                        if (tc.touchId.ReadValue() != _activePointerId) continue;

                        if (tc.press.isPressed)
                        {
                            _dragCurrentPx = tc.position.ReadValue();
                            return ComputeDragSteerAndSwipes();
                        }

                        EndDrag();
                        return 0f;
                    }

                    EndDrag();
                }

                for (int i = 0; i < count; i++)
                {
                    TouchControl tc = touches[i];
                    if (tc.press.wasPressedThisFrame)
                    {
                        BeginDrag(tc.touchId.ReadValue(), tc.position.ReadValue());
                        return 0f;
                    }
                }
            }

            Mouse mouse = Mouse.current;
            if (mouse != null)
            {
                if (mouse.leftButton.wasPressedThisFrame)
                {
                    BeginDrag(-100, mouse.position.ReadValue());
                    return 0f;
                }
                if (_touchDragging && _activePointerId == -100 && mouse.leftButton.isPressed)
                {
                    _dragCurrentPx = mouse.position.ReadValue();
                    return ComputeDragSteerAndSwipes();
                }
                if (_touchDragging && _activePointerId == -100 && !mouse.leftButton.isPressed)
                {
                    EndDrag();
                }
            }

            return 0f;
        }
#else
        private float ReadTouchOrMouseLegacy()
        {
            if (UnityEngine.Input.touchCount > 0)
            {
                if (_touchDragging && _activePointerId >= 0)
                {
                    for (int i = 0; i < UnityEngine.Input.touchCount; i++)
                    {
                        UnityEngine.Touch t = UnityEngine.Input.GetTouch(i);
                        if (t.fingerId != _activePointerId) continue;

                        if (t.phase == UnityEngine.TouchPhase.Ended || t.phase == UnityEngine.TouchPhase.Canceled)
                        {
                            EndDrag();
                            return 0f;
                        }

                        _dragCurrentPx = t.position;
                        return ComputeDragSteerAndSwipes();
                    }

                    EndDrag();
                }

                for (int i = 0; i < UnityEngine.Input.touchCount; i++)
                {
                    UnityEngine.Touch t = UnityEngine.Input.GetTouch(i);
                    if (t.phase == UnityEngine.TouchPhase.Began)
                    {
                        BeginDrag(t.fingerId, t.position);
                        return 0f;
                    }
                }
            }

            if (UnityEngine.Input.GetMouseButtonDown(0))
            {
                BeginDrag(-100, UnityEngine.Input.mousePosition);
                return 0f;
            }
            if (_touchDragging && _activePointerId == -100 && UnityEngine.Input.GetMouseButton(0))
            {
                _dragCurrentPx = UnityEngine.Input.mousePosition;
                return ComputeDragSteerAndSwipes();
            }
            if (_touchDragging && _activePointerId == -100 && UnityEngine.Input.GetMouseButtonUp(0))
            {
                EndDrag();
            }

            return 0f;
        }
#endif

        private void BeginDrag(int pointerId, Vector2 positionPx)
        {
            _touchDragging = true;
            _activePointerId = pointerId;
            _dragOriginPx = positionPx;
            _dragCurrentPx = positionPx;
            _swipeNitroActive = false;
            _swipeBrakeActive = false;
        }

        private void EndDrag()
        {
            _touchDragging = false;
            _activePointerId = -1;
            _swipeNitroActive = false;
            _swipeBrakeActive = false;
        }

        private float ComputeDragSteerAndSwipes()
        {
            float width = Mathf.Max(1f, Screen.width);
            float height = Mathf.Max(1f, Screen.height);
            float spanNorm = IsPortrait ? portraitDragSpanNorm : landscapeDragSpanNorm;
            float spanPx = Mathf.Max(1f, width * spanNorm);

            Vector2 delta = _dragCurrentPx - _dragOriginPx;
            float deltaYNorm = delta.y / height;
            _swipeNitroActive = deltaYNorm >= nitroSwipeUpNorm;
            _swipeBrakeActive = deltaYNorm <= -brakeSwipeDownNorm;

            return Mathf.Clamp(delta.x / spanPx, -1f, 1f);
        }
    }
}
