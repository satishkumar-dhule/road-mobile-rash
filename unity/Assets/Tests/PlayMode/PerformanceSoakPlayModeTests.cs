using System;
using System.Collections;
using NUnit.Framework;
using SignalTrap.Core;
using UnityEngine.TestTools;

namespace SignalTrap.Tests.PlayMode
{
    [TestFixture]
    public sealed class PerformanceSoakPlayModeTests
    {
        private const int WarmupTicks = 120;
        private const int SoakTicks = 3600; // 60s @ 60 Hz
        private const int TicksPerFrameBatch = 60;
        private const float FixedDt = 1f / 60f;
        private const long MaxSteadyStateBytesAcross3600Ticks = 4096;

        [Test]
        public void FixedTimestepSimulation_3600Frames_IsBitDeterministicAcrossRuns()
        {
            (TrafficCar[] trafficA, PoliceUnit[] policeA, int eventsA) = RunDeterministic3600Ticks(seed: 2026);
            (TrafficCar[] trafficB, PoliceUnit[] policeB, int eventsB) = RunDeterministic3600Ticks(seed: 2026);

            Assert.AreEqual(eventsA, eventsB);
            Assert.AreEqual(trafficA.Length, trafficB.Length);
            Assert.AreEqual(policeA.Length, policeB.Length);

            for (int i = 0; i < trafficA.Length; i++)
            {
                Assert.AreEqual(trafficA[i].Id, trafficB[i].Id);
                Assert.AreEqual(trafficA[i].X, trafficB[i].X);
                Assert.AreEqual(trafficA[i].Z, trafficB[i].Z);
                Assert.AreEqual(trafficA[i].Speed, trafficB[i].Speed);
                Assert.AreEqual(trafficA[i].AiState, trafficB[i].AiState);
            }

            for (int i = 0; i < policeA.Length; i++)
            {
                Assert.AreEqual(policeA[i].Id, policeB[i].Id);
                Assert.AreEqual(policeA[i].X, policeB[i].X);
                Assert.AreEqual(policeA[i].Z, policeB[i].Z);
                Assert.AreEqual(policeA[i].Speed, policeB[i].Speed);
                Assert.AreEqual(policeA[i].State, policeB[i].State);
            }
        }

        [UnityTest]
        public IEnumerator SimulationSoak_3600FixedTicks_BoundedGcZeroNaNsAndPoolInvariants()
        {
            var trafficPool = new TrafficCarPool(HighwayConstants.TrafficPoolCapacity, seed: 777);
            var policePool = new PoliceInterceptorPool(HighwayConstants.PolicePoolCapacity);
            var eventBus = new SignalTrapEventBus();

            trafficPool.ResetForRace(isLeftHandTraffic: false, RashDifficulty.Overdrive);
            policePool.ResetForRace();

            int observedTypedEvents = 0;
            Action<TurnSignalToggledEvent> onSignal = _ => observedTypedEvents++;
            Action<PettyBlockEngagedEvent> onBlock = _ => observedTypedEvents++;
            Action<VehicleCollisionEvent> onCollision = _ => observedTypedEvents++;
            eventBus.Subscribe(onSignal);
            eventBus.Subscribe(onBlock);
            eventBus.Subscribe(onCollision);

            var trafficScratch = new TrafficCar[HighwayConstants.TrafficPoolCapacity];
            var policeScratch = new PoliceUnit[HighwayConstants.PolicePoolCapacity];
            var config = SignalTrapConfig.Default;

            // Pre-cached zero-alloc callbacks
            Action<TrafficCar> onEngaged = _ => eventBus.Emit(new PettyBlockEngagedEvent(1, default, TrafficKind.Sedan, false));
            Action<TrafficCar> onBaited = _ => eventBus.Emit(new PettyBlockEngagedEvent(1, default, TrafficKind.Sedan, true));
            Action<TrafficCar, float> onTrafficCollision = (car, _) => eventBus.Emit(new VehicleCollisionEvent(car.X, car.Z, 0.5f, false));
            Action<PoliceUnit, int, float> onPoliceImpact = (unit, _, _) => eventBus.Emit(new VehicleCollisionEvent(unit.X, unit.Z, 0.8f, false));

            float playerX = HighwayConstants.LaneCentersNorm[2];
            float playerZ = 0f;
            float playerSpeedMph = 84f;
            ExitObjective currentExit = SignalTrapAiEngine.BuildNextExit(playerZ, HighwayConstants.LapLengthM, false, 0, config, new System.Random(19));
            int exitSeq = 1;
            var exitRng = new System.Random(19);

            // Warmup phase
            for (int tick = 0; tick < WarmupTicks; tick++)
            {
                StepSingleTick(
                    tick,
                    ref playerX,
                    ref playerZ,
                    ref playerSpeedMph,
                    ref currentExit,
                    ref exitSeq,
                    exitRng,
                    config,
                    trafficPool,
                    policePool,
                    eventBus,
                    trafficScratch,
                    policeScratch,
                    onEngaged,
                    onBaited,
                    onTrafficCollision,
                    onPoliceImpact);
            }

            yield return null;

            long totalSteadyAllocatedBytes = 0;
            int totalSimulatedTicks = 0;

            for (int batchStart = 0; batchStart < SoakTicks; batchStart += TicksPerFrameBatch)
            {
                long before = GC.GetAllocatedBytesForCurrentThread();

                for (int i = 0; i < TicksPerFrameBatch; i++)
                {
                    int tick = WarmupTicks + batchStart + i;
                    StepSingleTick(
                        tick,
                        ref playerX,
                        ref playerZ,
                        ref playerSpeedMph,
                        ref currentExit,
                        ref exitSeq,
                        exitRng,
                        config,
                        trafficPool,
                        policePool,
                        eventBus,
                        trafficScratch,
                        policeScratch,
                        onEngaged,
                        onBaited,
                        onTrafficCollision,
                        onPoliceImpact);

                    Assert.LessOrEqual(trafficPool.ActiveCount, trafficPool.Capacity);
                    Assert.LessOrEqual(policePool.ActiveCount, policePool.Capacity);

                    var tList = trafficPool.CurrentList;
                    for (int c = 0; c < tList.Count; c++)
                    {
                        TrafficCar car = tList[c];
                        Assert.IsFalse(float.IsNaN(car.X) || float.IsInfinity(car.X));
                        Assert.IsFalse(float.IsNaN(car.Z) || float.IsInfinity(car.Z));
                        Assert.IsFalse(float.IsNaN(car.Speed) || float.IsInfinity(car.Speed));
                        Assert.IsFalse(float.IsNaN(car.PettyTimer) || float.IsInfinity(car.PettyTimer));
                    }

                    var pList = policePool.CurrentList;
                    for (int p = 0; p < pList.Count; p++)
                    {
                        PoliceUnit unit = pList[p];
                        Assert.IsFalse(float.IsNaN(unit.X) || float.IsInfinity(unit.X));
                        Assert.IsFalse(float.IsNaN(unit.Z) || float.IsInfinity(unit.Z));
                        Assert.IsFalse(float.IsNaN(unit.Speed) || float.IsInfinity(unit.Speed));
                        Assert.IsFalse(float.IsNaN(unit.Hp) || float.IsInfinity(unit.Hp));
                        Assert.IsFalse(float.IsNaN(unit.SpinAngle) || float.IsInfinity(unit.SpinAngle));
                    }

                    totalSimulatedTicks++;
                }

                long after = GC.GetAllocatedBytesForCurrentThread();
                if (after > before)
                {
                    totalSteadyAllocatedBytes += (after - before);
                }

                yield return null;
            }

            eventBus.Unsubscribe(onSignal);
            eventBus.Unsubscribe(onBlock);
            eventBus.Unsubscribe(onCollision);

            Assert.GreaterOrEqual(totalSimulatedTicks, SoakTicks);
            Assert.Greater(observedTypedEvents, 0);
            Assert.LessOrEqual(
                totalSteadyAllocatedBytes,
                MaxSteadyStateBytesAcross3600Ticks,
                $"Steady-state 3,600-tick soak allocated {totalSteadyAllocatedBytes} bytes (limit {MaxSteadyStateBytesAcross3600Ticks}).");
        }

        private static (TrafficCar[] traffic, PoliceUnit[] police, int eventCount) RunDeterministic3600Ticks(int seed)
        {
            var trafficPool = new TrafficCarPool(HighwayConstants.TrafficPoolCapacity, seed: seed);
            var policePool = new PoliceInterceptorPool(HighwayConstants.PolicePoolCapacity);
            var eventBus = new SignalTrapEventBus();

            trafficPool.ResetForRace(isLeftHandTraffic: false, RashDifficulty.Street);
            policePool.ResetForRace();

            int eventCount = 0;
            eventBus.Subscribe<TurnSignalToggledEvent>(_ => eventCount++);
            eventBus.Subscribe<PettyBlockEngagedEvent>(_ => eventCount++);
            eventBus.Subscribe<VehicleCollisionEvent>(_ => eventCount++);

            var trafficScratch = new TrafficCar[HighwayConstants.TrafficPoolCapacity];
            var policeScratch = new PoliceUnit[HighwayConstants.PolicePoolCapacity];
            var config = SignalTrapConfig.Default;

            Action<TrafficCar> onEngaged = _ => eventBus.Emit(new PettyBlockEngagedEvent(1, default, TrafficKind.Sedan, false));
            Action<TrafficCar> onBaited = _ => eventBus.Emit(new PettyBlockEngagedEvent(1, default, TrafficKind.Sedan, true));
            Action<TrafficCar, float> onTrafficCollision = (car, _) => eventBus.Emit(new VehicleCollisionEvent(car.X, car.Z, 0.5f, false));
            Action<PoliceUnit, int, float> onPoliceImpact = (unit, _, _) => eventBus.Emit(new VehicleCollisionEvent(unit.X, unit.Z, 0.8f, false));

            float playerX = HighwayConstants.LaneCentersNorm[1];
            float playerZ = 0f;
            float playerSpeedMph = 78f;
            var exitRng = new System.Random(seed + 1);
            ExitObjective currentExit = SignalTrapAiEngine.BuildNextExit(playerZ, HighwayConstants.LapLengthM, false, 0, config, exitRng);
            int exitSeq = 1;

            for (int tick = 0; tick < SoakTicks; tick++)
            {
                StepSingleTick(
                    tick,
                    ref playerX,
                    ref playerZ,
                    ref playerSpeedMph,
                    ref currentExit,
                    ref exitSeq,
                    exitRng,
                    config,
                    trafficPool,
                    policePool,
                    eventBus,
                    trafficScratch,
                    policeScratch,
                    onEngaged,
                    onBaited,
                    onTrafficCollision,
                    onPoliceImpact);
            }

            int tCount = trafficPool.CopySnapshot(trafficScratch);
            int pCount = policePool.CopySnapshot(policeScratch);
            Array.Resize(ref trafficScratch, tCount);
            Array.Resize(ref policeScratch, pCount);
            return (trafficScratch, policeScratch, eventCount);
        }

        private static void StepSingleTick(
            int tick,
            ref float playerX,
            ref float playerZ,
            ref float playerSpeedMph,
            ref ExitObjective currentExit,
            ref int exitSeq,
            System.Random exitRng,
            SignalTrapConfig config,
            TrafficCarPool trafficPool,
            PoliceInterceptorPool policePool,
            SignalTrapEventBus eventBus,
            TrafficCar[] trafficScratch,
            PoliceUnit[] policeScratch,
            Action<TrafficCar> onEngaged,
            Action<TrafficCar> onBaited,
            Action<TrafficCar, float> onTrafficCollision,
            Action<PoliceUnit, int, float> onPoliceImpact)
        {
            int cycle = tick % 240;
            SignalDirection sig = cycle < 80
                ? SignalDirection.Right
                : cycle < 160
                    ? SignalDirection.Left
                    : SignalDirection.None;
            bool justCancelled = cycle == 160;
            bool braking = cycle >= 145 && cycle < 170;
            bool nitro = cycle >= 200;

            if (cycle == 0 || cycle == 80 || cycle == 160)
            {
                eventBus.Emit(new TurnSignalToggledEvent(sig, sig != SignalDirection.None));
            }

            playerSpeedMph = braking
                ? MathF.Max(45f, playerSpeedMph - 35f * FixedDt)
                : nitro
                    ? MathF.Min(138f, playerSpeedMph + 42f * FixedDt)
                    : 86f + MathF.Sin(tick * 0.03f) * 14f;

            (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(currentExit, playerZ);
            float targetX = sig == SignalDirection.Right ? 0.55f : sig == SignalDirection.Left ? -0.55f : 0f;
            playerX = Math.Clamp(playerX + Math.Clamp(targetX - playerX, -1.2f * FixedDt, 1.2f * FixedDt), minX, maxX);
            playerZ += playerSpeedMph * HighwayConstants.MphToMs * FixedDt;

            if (playerZ > currentExit.ExitZ + HighwayConstants.ExitRampTailM)
            {
                currentExit = SignalTrapAiEngine.BuildNextExit(playerZ, HighwayConstants.LapLengthM, false, exitSeq++, config, exitRng);
            }

            if (cycle == 10 || cycle == 90)
            {
                trafficPool.LockClosestAdjacentBlockerNow(playerX, playerZ, playerSpeedMph, sig, onEngaged);
            }

            trafficPool.StepAll(
                FixedDt,
                playerX,
                playerZ,
                playerSpeedMph,
                braking,
                sig,
                justCancelled,
                isLeftHandTraffic: false,
                config: config,
                exitObjective: currentExit,
                onEngaged: onEngaged,
                onBaited: onBaited,
                onCollision: onTrafficCollision);

            int heat = (tick / 600) % 4;
            policePool.StepAll(
                FixedDt,
                heat,
                playerX,
                playerZ,
                playerSpeedMph,
                nitro,
                playerLateralVel: 0.25f,
                onPlayerImpact: onPoliceImpact);

            trafficPool.CopySnapshot(trafficScratch);
            policePool.CopySnapshot(policeScratch);
        }
    }
}
