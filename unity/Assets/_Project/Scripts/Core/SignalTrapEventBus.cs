using System;
using System.Collections.Generic;

namespace SignalTrap.Core
{
    public interface ISignalTrapEvent
    {
    }

    public readonly struct TurnSignalToggledEvent : ISignalTrapEvent
    {
        public readonly SignalDirection Direction;
        public readonly bool IsActive;

        public TurnSignalToggledEvent(SignalDirection direction, bool isActive)
        {
            Direction = direction;
            IsActive = isActive;
        }
    }

    public readonly struct ExitApproachingEvent : ISignalTrapEvent
    {
        public readonly float DistanceMeters;
        public readonly int ExitLaneIndex;
        public readonly string ExitName;
        public readonly bool IsRightSide;

        public ExitApproachingEvent(
            float distanceMeters,
            int exitLaneIndex,
            string exitName,
            bool isRightSide)
        {
            DistanceMeters = distanceMeters;
            ExitLaneIndex = exitLaneIndex;
            ExitName = exitName ?? string.Empty;
            IsRightSide = isRightSide;
        }
    }

    public readonly struct ExitResultEvent : ISignalTrapEvent
    {
        public readonly bool Success;
        public readonly MergeQuality Rating;
        public readonly string ExitName;
        public readonly int CashDelta;

        public ExitResultEvent(
            bool success,
            MergeQuality rating,
            string exitName,
            int cashDelta)
        {
            Success = success;
            Rating = rating;
            ExitName = exitName ?? string.Empty;
            CashDelta = cashDelta;
        }
    }

    public readonly struct PettyBlockEngagedEvent : ISignalTrapEvent
    {
        public readonly int AiVehicleId;
        public readonly RgbaColor CarColor;
        public readonly TrafficKind Kind;
        public readonly bool IsBaited;

        public PettyBlockEngagedEvent(
            int aiVehicleId,
            RgbaColor carColor,
            TrafficKind kind,
            bool isBaited = false)
        {
            AiVehicleId = aiVehicleId;
            CarColor = carColor;
            Kind = kind;
            IsBaited = isBaited;
        }
    }

    public readonly struct VehicleCollisionEvent : ISignalTrapEvent
    {
        public readonly float X;
        public readonly float Z;
        public readonly float Impulse;
        public readonly bool IsWreck;

        public VehicleCollisionEvent(float x, float z, float impulse, bool isWreck)
        {
            X = x;
            Z = z;
            Impulse = impulse;
            IsWreck = isWreck;
        }
    }

    /// <summary>
    /// Zero-allocation-iteration event bus decoupled from UnityEngine.
    /// Generic Emit&lt;T&gt; avoids boxing value-type event structs.
    /// </summary>
    public sealed class SignalTrapEventBus
    {
        private readonly List<Action<ISignalTrapEvent>> _untypedListeners = new List<Action<ISignalTrapEvent>>(4);
        private readonly Dictionary<Type, List<Delegate>> _typedListeners = new Dictionary<Type, List<Delegate>>(8);

        public int UntypedListenerCount => _untypedListeners.Count;

        public void Subscribe(Action<ISignalTrapEvent> listener)
        {
            if (listener == null) throw new ArgumentNullException(nameof(listener));
            if (!_untypedListeners.Contains(listener))
            {
                _untypedListeners.Add(listener);
            }
        }

        public void Unsubscribe(Action<ISignalTrapEvent> listener)
        {
            if (listener != null)
            {
                _untypedListeners.Remove(listener);
            }
        }

        public void Subscribe<TEvent>(Action<TEvent> listener) where TEvent : struct, ISignalTrapEvent
        {
            if (listener == null) throw new ArgumentNullException(nameof(listener));
            Type key = typeof(TEvent);
            if (!_typedListeners.TryGetValue(key, out List<Delegate>? list))
            {
                list = new List<Delegate>(4);
                _typedListeners[key] = list;
            }
            if (!list.Contains(listener))
            {
                list.Add(listener);
            }
        }

        public void Unsubscribe<TEvent>(Action<TEvent> listener) where TEvent : struct, ISignalTrapEvent
        {
            if (listener == null) return;
            if (_typedListeners.TryGetValue(typeof(TEvent), out List<Delegate>? list))
            {
                list.Remove(listener);
            }
        }

        public void Emit<TEvent>(TEvent evt) where TEvent : struct, ISignalTrapEvent
        {
            if (_typedListeners.TryGetValue(typeof(TEvent), out List<Delegate>? typed))
            {
                for (int i = 0; i < typed.Count; i++)
                {
                    ((Action<TEvent>)typed[i])(evt);
                }
            }

            if (_untypedListeners.Count > 0)
            {
                ISignalTrapEvent boxed = evt;
                for (int i = 0; i < _untypedListeners.Count; i++)
                {
                    _untypedListeners[i](boxed);
                }
            }
        }

        public void Clear()
        {
            _untypedListeners.Clear();
            _typedListeners.Clear();
        }
    }
}
