using System;
using System.Collections.Generic;
using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class SignalTrapEventBusTests
    {
        [Test]
        public void SubscribeAndEmit_TypedListenersReceiveOnlyMatchingEvents()
        {
            SignalTrapEventBus bus = new SignalTrapEventBus();
            List<TurnSignalToggledEvent> signals = new List<TurnSignalToggledEvent>();
            List<ExitResultEvent> exits = new List<ExitResultEvent>();

            Action<TurnSignalToggledEvent> onSignal = e => signals.Add(e);
            Action<ExitResultEvent> onExit = e => exits.Add(e);

            bus.Subscribe(onSignal);
            bus.Subscribe(onExit);
            Assert.AreEqual(0, bus.UntypedListenerCount);

            bus.Emit(new TurnSignalToggledEvent(SignalDirection.Left, true));
            Assert.AreEqual(1, signals.Count);
            Assert.AreEqual(SignalDirection.Left, signals[0].Direction);
            Assert.IsTrue(signals[0].IsActive);
            Assert.AreEqual(0, exits.Count);

            bus.Emit(new ExitResultEvent(true, MergeQuality.CleanMerge, "MIDTOWN RAMP", 250));
            Assert.AreEqual(1, signals.Count);
            Assert.AreEqual(1, exits.Count);
            Assert.AreEqual("MIDTOWN RAMP", exits[0].ExitName);
            Assert.AreEqual(250, exits[0].CashDelta);
        }

        [Test]
        public void UntypedSubscribe_TracksListenerCountAndReceivesBoxedEvents()
        {
            SignalTrapEventBus bus = new SignalTrapEventBus();
            List<ISignalTrapEvent> received = new List<ISignalTrapEvent>();
            Action<ISignalTrapEvent> listener = e => received.Add(e);

            Assert.AreEqual(0, bus.UntypedListenerCount);
            bus.Subscribe(listener);
            bus.Subscribe(listener); // Duplicate ignored
            Assert.AreEqual(1, bus.UntypedListenerCount);

            bus.Emit(new PettyBlockEngagedEvent(42, RgbaColor.FromHex(0xFFB8453Eu), TrafficKind.Muscle, isBaited: true));
            bus.Emit(new VehicleCollisionEvent(0.25f, 88f, 12.5f, isWreck: true));

            Assert.AreEqual(2, received.Count);
            Assert.IsInstanceOf<PettyBlockEngagedEvent>(received[0]);
            Assert.IsInstanceOf<VehicleCollisionEvent>(received[1]);

            PettyBlockEngagedEvent petty = (PettyBlockEngagedEvent)received[0];
            Assert.AreEqual(42, petty.AiVehicleId);
            Assert.AreEqual(TrafficKind.Muscle, petty.Kind);
            Assert.IsTrue(petty.IsBaited);

            VehicleCollisionEvent col = (VehicleCollisionEvent)received[1];
            Assert.AreEqual(0.25f, col.X, 1e-4f);
            Assert.AreEqual(88f, col.Z, 1e-4f);
            Assert.IsTrue(col.IsWreck);

            bus.Unsubscribe(listener);
            Assert.AreEqual(0, bus.UntypedListenerCount);
        }

        [Test]
        public void UnsubscribeAndClear_StopDeliverySafelyAndAllowResubscribe()
        {
            SignalTrapEventBus bus = new SignalTrapEventBus();
            int typedA = 0;
            int typedB = 0;
            int untyped = 0;

            Action<TurnSignalToggledEvent> handlerA = _ => typedA++;
            Action<TurnSignalToggledEvent> handlerB = _ => typedB++;
            Action<ISignalTrapEvent> untypedHandler = _ => untyped++;

            bus.Subscribe(handlerA);
            bus.Subscribe(handlerA); // Duplicate ignored
            bus.Subscribe(handlerB);
            bus.Subscribe(untypedHandler);
            Assert.AreEqual(1, bus.UntypedListenerCount);

            bus.Emit(new TurnSignalToggledEvent(SignalDirection.Right, true));
            Assert.AreEqual(1, typedA);
            Assert.AreEqual(1, typedB);
            Assert.AreEqual(1, untyped);

            bus.Unsubscribe(handlerA);
            bus.Emit(new TurnSignalToggledEvent(SignalDirection.Right, false));
            Assert.AreEqual(1, typedA);
            Assert.AreEqual(2, typedB);
            Assert.AreEqual(2, untyped);

            bus.Clear();
            Assert.AreEqual(0, bus.UntypedListenerCount);
            bus.Emit(new TurnSignalToggledEvent(SignalDirection.Left, true));
            Assert.AreEqual(1, typedA);
            Assert.AreEqual(2, typedB);
            Assert.AreEqual(2, untyped);

            // Re-subscribing after Clear works
            bus.Subscribe(handlerA);
            bus.Emit(new TurnSignalToggledEvent(SignalDirection.Left, true));
            Assert.AreEqual(2, typedA);
        }

        [Test]
        public void NullArgumentsAndSeparateInstances_AreSafelyIsolated()
        {
            SignalTrapEventBus bus1 = new SignalTrapEventBus();
            SignalTrapEventBus bus2 = new SignalTrapEventBus();

            Assert.Throws<ArgumentNullException>(() => bus1.Subscribe((Action<ISignalTrapEvent>)null));
            Assert.Throws<ArgumentNullException>(() => bus1.Subscribe((Action<TurnSignalToggledEvent>)null));
            Assert.DoesNotThrow(() => bus1.Unsubscribe((Action<ISignalTrapEvent>)null));
            Assert.DoesNotThrow(() => bus1.Unsubscribe((Action<TurnSignalToggledEvent>)null));

            int bus1Hits = 0;
            int bus2Hits = 0;
            bus1.Subscribe<ExitApproachingEvent>(_ => bus1Hits++);
            bus2.Subscribe<ExitApproachingEvent>(_ => bus2Hits++);

            bus1.Emit(new ExitApproachingEvent(120f, 1, null, true));
            Assert.AreEqual(1, bus1Hits);
            Assert.AreEqual(0, bus2Hits);

            ExitApproachingEvent approach = new ExitApproachingEvent(80f, 0, null, false);
            Assert.AreEqual(string.Empty, approach.ExitName);

            ExitResultEvent result = new ExitResultEvent(false, MergeQuality.MissedExit, null, -75);
            Assert.AreEqual(string.Empty, result.ExitName);
        }
    }
}
