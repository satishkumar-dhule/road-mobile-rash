using System;
using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class SignalTrapAiEngineTests
    {
        private const float Eps = 1e-4f;

        private static TrafficCar MakeSedan(
            int id = 1,
            float x = 0.22f,
            float z = 10f,
            float speed = 60f,
            bool oncoming = false,
            TrafficKind kind = TrafficKind.Sedan,
            PettyAiState aiState = PettyAiState.Cruising,
            float pettyTimer = 0f,
            float reactionDelay = 0.30f,
            float targetOffsetZ = 3f,
            SignalDirection blinkerDir = SignalDirection.None)
        {
            return new TrafficCar(
                id: id,
                x: x,
                z: z,
                speed: speed,
                oncoming: oncoming,
                kind: kind,
                color: RgbaColor.FromHex(0xFF4B9699u),
                aiState: aiState,
                pettyTimer: pettyTimer,
                reactionDelay: reactionDelay,
                targetOffsetZ: targetOffsetZ,
                blinkerDir: blinkerDir);
        }

        [Test]
        public void BuildNextExit_WithSameSeed_IsDeterministic()
        {
            ExitObjective a = SignalTrapAiEngine.BuildNextExit(100f, 5000f, false, 0, SignalTrapConfig.Default, new Random(42));
            ExitObjective b = SignalTrapAiEngine.BuildNextExit(100f, 5000f, false, 0, SignalTrapConfig.Default, new Random(42));

            Assert.AreEqual(a.ExitNumber, b.ExitNumber);
            Assert.AreEqual(a.ExitName, b.ExitName);
            Assert.AreEqual(a.ExitLaneIndex, b.ExitLaneIndex);
            Assert.AreEqual(a.StartZ, b.StartZ, Eps);
            Assert.AreEqual(a.ExitZ, b.ExitZ, Eps);
            Assert.AreEqual(a.IsRightSide, b.IsRightSide);
        }

        [Test]
        public void BuildNextExit_RespectsLhtVsRhtSideAndSequence()
        {
            ExitObjective rht0 = SignalTrapAiEngine.BuildNextExit(0f, 4000f, false, 0, SignalTrapConfig.Default, new Random(7));
            Assert.IsTrue(rht0.IsRightSide);
            Assert.AreEqual(1, rht0.ExitLaneIndex);
            Assert.AreEqual(47, rht0.ExitNumber);
            Assert.AreEqual("MIDTOWN RAMP", rht0.ExitName);
            Assert.Greater(rht0.TargetCenterX, 0f);

            ExitObjective lht0 = SignalTrapAiEngine.BuildNextExit(0f, 4000f, true, 0, SignalTrapConfig.Default, new Random(7));
            Assert.IsFalse(lht0.IsRightSide);
            Assert.AreEqual(0, lht0.ExitLaneIndex);
            Assert.Less(lht0.TargetCenterX, 0f);

            ExitObjective seq1 = SignalTrapAiEngine.BuildNextExit(500f, 4000f, false, 1, SignalTrapConfig.Default, new Random(7));
            Assert.IsNotEmpty(seq1.ExitName);
            Assert.Greater(seq1.ExitNumber, 0);
            Assert.AreNotEqual(rht0.ExitName, seq1.ExitName);
        }

        [Test]
        public void BuildNextExit_AlwaysExcludesStartFinishArchwayZone()
        {
            float lapLen = HighwayConstants.LapLengthM;
            Random rng = new Random(12345);

            // Sweep starting positions across the entire lap including near lap boundaries
            for (int step = 0; step < 120; step++)
            {
                float currentZ = step * 40f;
                ExitObjective exit = SignalTrapAiEngine.BuildNextExit(
                    currentZ,
                    lapLen * 3f,
                    (step % 2) == 0,
                    step,
                    SignalTrapConfig.Default,
                    rng);

                float modLap = exit.ExitZ % lapLen;
                if (modLap < 0f) modLap += lapLen;

                Assert.GreaterOrEqual(modLap, 140f - Eps, $"Exit too close after archway at currentZ={currentZ}, exitZ={exit.ExitZ}");
                Assert.LessOrEqual(modLap, lapLen - 150f + Eps, $"Exit too close before archway at currentZ={currentZ}, exitZ={exit.ExitZ}");
                Assert.GreaterOrEqual(exit.StartZ, currentZ - Eps);
                Assert.LessOrEqual(exit.StartZ, exit.ExitZ);
            }
        }

        [Test]
        public void PickBlockLine_HandlesRivalRegularAndNegativeIds()
        {
            Assert.AreEqual("NOPE! MY LANE!", SignalTrapAiEngine.PickBlockLine(3, isRival: true));
            Assert.AreEqual("NOPE! MY LANE!", SignalTrapAiEngine.PickBlockLine(99, isRival: true));

            string line0 = SignalTrapAiEngine.PickBlockLine(0);
            string line5 = SignalTrapAiEngine.PickBlockLine(5);
            Assert.AreEqual(line0, line5);
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBlockLine(-1));
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBlockLine(int.MinValue));
        }

        [Test]
        public void PickBaitLine_WrapsDeterministicallyAndHandlesMinValue()
        {
            string bait0 = SignalTrapAiEngine.PickBaitLine(0);
            string bait4 = SignalTrapAiEngine.PickBaitLine(4);
            Assert.AreEqual(bait0, bait4);
            Assert.AreNotEqual(bait0, SignalTrapAiEngine.PickBaitLine(1));
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBaitLine(-7));
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBaitLine(int.MinValue));
        }

        [Test]
        public void ComputeMatchedSpeed_ClampsToBounds()
        {
            Assert.AreEqual(75f, SignalTrapAiEngine.ComputeMatchedSpeed(70f, 5f), Eps);
            Assert.AreEqual(12f, SignalTrapAiEngine.ComputeMatchedSpeed(10f, -20f), Eps);
            Assert.AreEqual(175f, SignalTrapAiEngine.ComputeMatchedSpeed(170f, 25f), Eps);
            Assert.AreEqual(30f, SignalTrapAiEngine.ComputeMatchedSpeed(20f, -5f, minSpeedMph: 30f, maxSpeedMph: 90f), Eps);
            Assert.AreEqual(90f, SignalTrapAiEngine.ComputeMatchedSpeed(100f, 10f, minSpeedMph: 30f, maxSpeedMph: 90f), Eps);
        }

        [Test]
        public void StepTrafficCar_IgnoresOncomingTrucksAndBikes()
        {
            SignalTrapConfig cfg = SignalTrapConfig.Default;
            TrafficCar[] ignored =
            {
                MakeSedan(oncoming: true),
                MakeSedan(kind: TrafficKind.HeavyTruck),
                MakeSedan(kind: TrafficKind.Bicycle),
                MakeSedan(kind: TrafficKind.EBike)
            };

            for (int i = 0; i < ignored.Length; i++)
            {
                bool engaged = false;
                bool baited = false;
                TrafficCar next = SignalTrapAiEngine.StepTrafficCar(
                    ignored[i], 0.05f, -0.22f, 8f, 65f, false, SignalDirection.Right, false, cfg,
                    _ => engaged = true,
                    _ => baited = true);

                Assert.AreEqual(PettyAiState.Cruising, next.AiState);
                Assert.AreEqual(ignored[i].Speed, next.Speed, Eps);
                Assert.AreEqual(ignored[i].X, next.X, Eps);
                Assert.IsFalse(engaged);
                Assert.IsFalse(baited);
            }
        }

        [Test]
        public void StepTrafficCar_Wrecked_DeceleratesAndDriftsOutwardClamped()
        {
            TrafficCar rightWreck = MakeSedan(x: 1.15f, speed: 10f, aiState: PettyAiState.Wrecked);
            TrafficCar nextRight = SignalTrapAiEngine.StepTrafficCar(
                rightWreck, 0.5f, 0f, 0f, 60f, false, SignalDirection.None, false, SignalTrapConfig.Default);
            Assert.AreEqual(0f, nextRight.Speed, Eps);
            Assert.AreEqual(1.18f, nextRight.X, Eps);

            TrafficCar leftWreck = MakeSedan(x: -0.50f, speed: 50f, aiState: PettyAiState.Wrecked);
            TrafficCar nextLeft = SignalTrapAiEngine.StepTrafficCar(
                leftWreck, 0.2f, 0f, 0f, 60f, false, SignalDirection.None, false, SignalTrapConfig.Default);
            Assert.AreEqual(37f, nextLeft.Speed, Eps);
            Assert.Less(nextLeft.X, -0.50f);
        }

        [Test]
        public void StepTrafficCar_CruisingToSignalTriggeredToSpeedMatchBlock()
        {
            SignalTrapConfig cfg = SignalTrapConfig.Default;
            TrafficCar car = MakeSedan(x: 0.22f, z: 10f, speed: 60f, reactionDelay: 0.30f);

            int engagedCount = 0;
            // Player at x=-0.22 signals right toward adjacent car at x=+0.22 (dx = +0.44)
            TrafficCar triggered = SignalTrapAiEngine.StepTrafficCar(
                car, 0.05f, -0.22f, 8f, 65f, false, SignalDirection.Right, false, cfg,
                _ => engagedCount++);

            Assert.AreEqual(PettyAiState.SignalTriggered, triggered.AiState);
            Assert.AreEqual(SignalDirection.Left, triggered.BlinkerDir);
            Assert.AreEqual(0.30f, triggered.PettyTimer, Eps);
            Assert.AreEqual(0, engagedCount);

            // Step partially through reaction delay
            TrafficCar waiting = SignalTrapAiEngine.StepTrafficCar(
                triggered, 0.15f, -0.22f, 8f, 65f, false, SignalDirection.Right, false, cfg,
                _ => engagedCount++);
            Assert.AreEqual(PettyAiState.SignalTriggered, waiting.AiState);
            Assert.AreEqual(0.15f, waiting.PettyTimer, Eps);
            Assert.AreEqual(0, engagedCount);

            // Finish reaction delay -> engages SpeedMatchBlock
            TrafficCar blocking = SignalTrapAiEngine.StepTrafficCar(
                waiting, 0.16f, -0.22f, 8f, 65f, false, SignalDirection.Right, false, cfg,
                _ => engagedCount++);
            Assert.AreEqual(PettyAiState.SpeedMatchBlock, blocking.AiState);
            Assert.IsTrue(blocking.PettyEngagedOnce);
            Assert.AreEqual(4.6f, blocking.PettyTimer, Eps);
            Assert.AreEqual(1, engagedCount);
        }

        [Test]
        public void StepTrafficCar_ZeroReactionDelay_EngagesImmediately()
        {
            TrafficCar car = MakeSedan(x: -0.22f, z: 11f, reactionDelay: 0f);
            bool engaged = false;

            TrafficCar next = SignalTrapAiEngine.StepTrafficCar(
                car, 0.02f, 0.22f, 9f, 70f, false, SignalDirection.Left, false, SignalTrapConfig.Default,
                _ => engaged = true);

            Assert.IsTrue(engaged);
            Assert.AreEqual(PettyAiState.SpeedMatchBlock, next.AiState);
            Assert.AreEqual(SignalDirection.Right, next.BlinkerDir);
        }

        [Test]
        public void StepTrafficCar_SignalTriggeredCancelsWhenPlayerDropsSignal()
        {
            TrafficCar triggered = MakeSedan(x: 0.22f, z: 10f, aiState: PettyAiState.SignalTriggered, pettyTimer: 0.20f, blinkerDir: SignalDirection.Left);
            TrafficCar next = SignalTrapAiEngine.StepTrafficCar(
                triggered, 0.05f, -0.22f, 8f, 65f, false, SignalDirection.None, false, SignalTrapConfig.Default);

            Assert.AreEqual(PettyAiState.Cruising, next.AiState);
            Assert.AreEqual(0f, next.PettyTimer, Eps);
            Assert.AreEqual(SignalDirection.None, next.BlinkerDir);
        }

        [Test]
        public void StepTrafficCar_SpeedMatchBlock_HoldsSpeedDuringBrakeLagThenBaits()
        {
            SignalTrapConfig cfg = SignalTrapConfig.Default;
            TrafficCar blocking = MakeSedan(
                x: 0.22f,
                z: 11f,
                speed: 70f,
                aiState: PettyAiState.SpeedMatchBlock,
                pettyTimer: 4.0f,
                reactionDelay: 0.30f,
                targetOffsetZ: 3.0f,
                blinkerDir: SignalDirection.Left);

            // Mild braking (speedGap = 8 < 16) within 0.30s lag holds pre-brake speed
            TrafficCar held = SignalTrapAiEngine.StepTrafficCar(
                blocking, 0.05f, -0.22f, 8f, 62f, true, SignalDirection.Right, false, cfg);
            Assert.AreEqual(PettyAiState.SpeedMatchBlock, held.AiState);
            Assert.AreEqual(70f, held.Speed, Eps);
            Assert.AreEqual(0.25f, held.ReactionDelay, Eps);

            // Hard braking (speedGap = 20 >= 16) baits blocker forward (+24 mph)
            bool baited = false;
            TrafficCar baitedCar = SignalTrapAiEngine.StepTrafficCar(
                held, 0.05f, -0.22f, 8f, 50f, true, SignalDirection.Right, false, cfg,
                onBaited: _ => baited = true);
            Assert.IsTrue(baited);
            Assert.AreEqual(PettyAiState.Baited, baitedCar.AiState);
            Assert.AreEqual(94f, baitedCar.Speed, Eps);
            Assert.AreEqual(SignalDirection.None, baitedCar.BlinkerDir);
        }

        [Test]
        public void StepTrafficCar_SpeedMatchBlock_CancellingSignalBaitsAndBaitedSettlesToCruising()
        {
            SignalTrapConfig cfg = SignalTrapConfig.Default;
            TrafficCar blocking = MakeSedan(
                x: 0.22f,
                z: 10f,
                speed: 60f,
                aiState: PettyAiState.SpeedMatchBlock,
                pettyTimer: 3.0f,
                blinkerDir: SignalDirection.Left);

            bool baited = false;
            // Player speeds past faster (90 > 60) and cancels signal -> negative overshoot (-24 mph)
            TrafficCar baitedCar = SignalTrapAiEngine.StepTrafficCar(
                blocking, 0.05f, -0.22f, 8f, 90f, false, SignalDirection.None, true, cfg,
                onBaited: _ => baited = true);

            Assert.IsTrue(baited);
            Assert.AreEqual(PettyAiState.Baited, baitedCar.AiState);
            Assert.AreEqual(36f, baitedCar.Speed, Eps);
            Assert.AreEqual(2.0f, baitedCar.PettyTimer, Eps);

            // Step past Baited timer -> returns to Cruising settling toward 58 mph
            TrafficCar settled = SignalTrapAiEngine.StepTrafficCar(
                baitedCar, 2.1f, -0.22f, 8f, 90f, false, SignalDirection.None, false, cfg);
            Assert.AreEqual(PettyAiState.Cruising, settled.AiState);
            Assert.AreEqual(0f, settled.PettyTimer, Eps);
            Assert.AreEqual(58f, settled.Speed, Eps);
        }

        [Test]
        public void StepTrafficCar_SpeedMatchBlock_ExpiresToCruisingWhenTimerRunsOut()
        {
            TrafficCar blocking = MakeSedan(
                x: 0.22f,
                z: 11f,
                speed: 65f,
                aiState: PettyAiState.SpeedMatchBlock,
                pettyTimer: 0.03f,
                blinkerDir: SignalDirection.Left);

            TrafficCar next = SignalTrapAiEngine.StepTrafficCar(
                blocking, 0.05f, -0.22f, 8f, 65f, false, SignalDirection.Right, false, SignalTrapConfig.Default);

            Assert.AreEqual(PettyAiState.Cruising, next.AiState);
            Assert.AreEqual(0f, next.PettyTimer, Eps);
            Assert.AreEqual(SignalDirection.None, next.BlinkerDir);
        }
    }
}
