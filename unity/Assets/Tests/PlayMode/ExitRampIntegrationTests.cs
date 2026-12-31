using System;
using System.Collections;
using NUnit.Framework;
using SignalTrap.Core;
using UnityEngine;
using UnityEngine.TestTools;

namespace SignalTrap.Tests.PlayMode
{
    [TestFixture]
    public sealed class ExitRampIntegrationTests
    {
        private const float FixedDt = 1f / 60f;

        [UnityTest]
        public IEnumerator FifthLaneExitApproach_SignalBaitAndDoublePumpFakeOut_ClearsExitSuccessfully()
        {
            var pool = new TrafficCarPool(HighwayConstants.TrafficPoolCapacity, seed: 42);
            pool.ResetForRace(isLeftHandTraffic: false, RashDifficulty.Street);

            float playerX = HighwayConstants.LaneCentersNorm[2]; // inner-right lane (0.22)
            float playerZ = 0f;
            float playerSpeedMph = 72f;
            var config = SignalTrapConfig.Default;

            ExitObjective exit = SignalTrapAiEngine.BuildNextExit(
                currentZ: playerZ,
                trackLength: HighwayConstants.LapLengthM,
                isLeftHandTraffic: false,
                sequenceIdx: 0,
                config: config,
                rng: new System.Random(101));

            int engagedEvents = 0;
            int baitedEvents = 0;
            bool engagedBlocker = false;
            bool baitedAtLeastOnce = false;
            bool enteredExitLane = false;

            // Phase 1: Approach exit while engaging right-lane blocker via turn signal
            SignalDirection signal = SignalDirection.Right;
            bool justCancelled = false;
            bool fakeOutTriggered = false;
            float fakeOutPauseSec = 0f;

            for (int frame = 0; frame < 600; frame++)
            {
                playerZ += playerSpeedMph * HighwayConstants.MphToMs * FixedDt;

                // Lock closest adjacent blocker when approaching within 200m of exit
                if (!engagedBlocker && (exit.ExitZ - playerZ) <= 220f)
                {
                    engagedBlocker = pool.LockClosestAdjacentBlockerNow(
                        playerX,
                        playerZ,
                        playerSpeedMph,
                        SignalDirection.Right,
                        _ => engagedEvents++);
                }

                // Double-pump fake-out: cancel signal & tap brakes once blocker is locked, then re-signal into clear lane
                if (engagedBlocker && !fakeOutTriggered && frame % 120 > 20)
                {
                    fakeOutTriggered = true;
                    signal = SignalDirection.None;
                    justCancelled = true;
                    fakeOutPauseSec = 0.25f;
                }
                else if (fakeOutTriggered && fakeOutPauseSec > 0f)
                {
                    justCancelled = false;
                    fakeOutPauseSec -= FixedDt;
                    if (fakeOutPauseSec <= 0f)
                    {
                        signal = SignalDirection.Right;
                    }
                }
                else
                {
                    justCancelled = false;
                }

                bool braking = fakeOutTriggered && fakeOutPauseSec > 0f;
                if (braking)
                {
                    playerSpeedMph = Mathf.Max(46f, playerSpeedMph - 45f * FixedDt);
                }
                else
                {
                    playerSpeedMph = Mathf.Min(78f, playerSpeedMph + 18f * FixedDt);
                }

                pool.StepAll(
                    FixedDt,
                    playerX,
                    playerZ,
                    playerSpeedMph,
                    braking,
                    signal,
                    justCancelled,
                    isLeftHandTraffic: false,
                    config: config,
                    exitObjective: exit,
                    onEngaged: _ => engagedEvents++,
                    onBaited: _ =>
                    {
                        baitedEvents++;
                        baitedAtLeastOnce = true;
                    });

                (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(exit, playerZ);

                // Steer smoothly into 5th deceleration lane once exit opens and blocker is baited
                if (maxX > HighwayConstants.PlayerMaxX + 0.05f && baitedAtLeastOnce)
                {
                    playerX = Mathf.Clamp(playerX + 1.4f * FixedDt, minX, maxX);
                    if (playerX > HighwayConstants.PlayerMaxX + 0.05f)
                    {
                        enteredExitLane = true;
                    }
                }

                if (playerZ >= exit.ExitZ)
                {
                    break;
                }

                if (frame % 10 == 0)
                {
                    yield return null;
                }
            }

            Assert.IsTrue(engagedBlocker || engagedEvents > 0, "Adjacent blocker should engage on turn signal.");
            Assert.IsTrue(baitedAtLeastOnce && baitedEvents >= 1, "Double-pump fake-out should bait the petty blocker.");
            Assert.GreaterOrEqual(playerZ, exit.ExitZ - config.ExitZoneHalfWidthM);
            Assert.IsTrue(enteredExitLane, "Player should enter widened 5th exit lane after baiting blocker.");

            MergeQuality quality = baitedAtLeastOnce ? MergeQuality.BaitedEscape : MergeQuality.CleanMerge;
            Assert.Greater(quality.BonusCash(), 0);
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBaitLine(1));
            Assert.IsNotEmpty(SignalTrapAiEngine.PickBlockLine(1, isRival: true));
        }

        [Test]
        public void MissedExitWindow_PastTailOnMainLanes_ScoresMissedExitPenalty()
        {
            ExitObjective exit = new ExitObjective(31, "HARBOR LOOP", 1, 0f, 450f, isRightSide: true);
            float playerZ = exit.ExitZ + HighwayConstants.ExitRampTailM + 5f;
            float playerX = HighwayConstants.LaneCentersNorm[1]; // stayed on inner-left main lane

            (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(exit, playerZ);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minX, 1e-4f);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxX, 1e-4f);

            bool exitedInWindow = Mathf.Abs(playerZ - exit.ExitZ) <= SignalTrapConfig.Default.ExitZoneHalfWidthM
                && playerX >= exit.TargetCenterX;
            Assert.IsFalse(exitedInWindow);

            MergeQuality result = exitedInWindow ? MergeQuality.CleanMerge : MergeQuality.MissedExit;
            Assert.AreEqual(MergeQuality.MissedExit, result);
            Assert.Less(result.BonusCash(), 0);
            Assert.AreEqual("MISSED EXIT", result.Label());
        }

        [UnityTest]
        public IEnumerator PolicePursuit_CaptureAndBustTimers_FillAtLowSpeedAndDrainOnEscape()
        {
            var police = new PoliceInterceptorPool(HighwayConstants.PolicePoolCapacity);
            police.ResetForRace();

            float playerX = HighwayConstants.LaneCentersNorm[2];
            float playerZ = 200f;
            float bustProgressSec = 0f;
            bool sawIntercept = false;
            bool sawFlankAndBox = false;
            bool busted = false;

            // Phase 1: High heat, low speed (< PoliceBustSpeedThresholdMph = 20 mph) so interceptors close in and bust
            for (int frame = 0; frame < 480; frame++)
            {
                float playerSpeedMph = 14f;
                playerZ += playerSpeedMph * HighwayConstants.MphToMs * FixedDt;

                (bool anyWithinCapture, float closestDist) = police.StepAll(
                    FixedDt,
                    heatLevel: 3,
                    playerX: playerX,
                    playerZ: playerZ,
                    playerSpeedMph: playerSpeedMph,
                    playerNitro: false,
                    playerLateralVel: 0f);

                for (int i = 0; i < police.CurrentList.Count; i++)
                {
                    if (police.CurrentList[i].State == PolicePursuitState.Intercept) sawIntercept = true;
                    if (police.CurrentList[i].State == PolicePursuitState.FlankAndBox) sawFlankAndBox = true;
                }

                if (anyWithinCapture && playerSpeedMph < HighwayConstants.PoliceBustSpeedThresholdMph)
                {
                    bustProgressSec += FixedDt;
                }
                else if (closestDist > HighwayConstants.PoliceBustEscapeM || playerSpeedMph >= HighwayConstants.PoliceEscapeSpeedMph)
                {
                    bustProgressSec = Mathf.Max(0f, bustProgressSec - FixedDt * (HighwayConstants.PoliceBustFillSec / HighwayConstants.PoliceBustDrainSec));
                }

                if (bustProgressSec >= HighwayConstants.PoliceBustFillSec)
                {
                    busted = true;
                    break;
                }

                if (frame % 15 == 0)
                {
                    yield return null;
                }
            }

            Assert.IsTrue(sawIntercept, "Police units should spawn in Intercept state.");
            Assert.IsTrue(sawFlankAndBox, "Police units should transition to FlankAndBox near player.");
            Assert.IsTrue(busted, "Slowing below bust speed inside capture range should fill bust timer to capture.");

            // Phase 2: Nitro escape / Heat reset drains bust meter and evades units
            float drainMeter = HighwayConstants.PoliceBustFillSec;
            int evadedCallbacks = 0;
            for (int frame = 0; frame < 180; frame++)
            {
                float escapeSpeedMph = 115f;
                playerZ += escapeSpeedMph * HighwayConstants.MphToMs * FixedDt;

                (bool anyWithinCapture, float closestDist) = police.StepAll(
                    FixedDt,
                    heatLevel: 0,
                    playerX: playerX,
                    playerZ: playerZ,
                    playerSpeedMph: escapeSpeedMph,
                    playerNitro: true,
                    playerLateralVel: 0f,
                    onEvadedAll: () => evadedCallbacks++);

                if (!anyWithinCapture && (closestDist > HighwayConstants.PoliceBustEscapeM || escapeSpeedMph >= HighwayConstants.PoliceEscapeSpeedMph))
                {
                    drainMeter = Mathf.Max(0f, drainMeter - FixedDt * (HighwayConstants.PoliceBustFillSec / HighwayConstants.PoliceBustDrainSec));
                }
            }

            Assert.AreEqual(0f, drainMeter, 1e-3f, "Bust meter should drain completely when escaping at high speed.");
            Assert.GreaterOrEqual(evadedCallbacks, 1, "Dropping Heat to 0 should evade remaining active cruisers.");
            Assert.AreEqual(0, police.ActiveCount);
        }
    }
}
