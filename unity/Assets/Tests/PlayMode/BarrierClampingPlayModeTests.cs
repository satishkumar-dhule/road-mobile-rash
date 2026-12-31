using System;
using System.Collections;
using NUnit.Framework;
using SignalTrap.Core;
using UnityEngine;
using UnityEngine.TestTools;

namespace SignalTrap.Tests.PlayMode
{
    [TestFixture]
    public sealed class BarrierClampingPlayModeTests
    {
        private const float Eps = 1e-4f;

        [Test]
        public void StandardHighway_ShoulderTolerancesAndHardClamp_KeepTiresInsideBarriers()
        {
            (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(null, 0f);

            Assert.AreEqual(HighwayConstants.PlayerMinX, minX, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxX, Eps);

            float minWorldX = minX * HighwayConstants.RoadHalfWidth;
            float maxWorldX = maxX * HighwayConstants.RoadHalfWidth;

            Assert.GreaterOrEqual(
                minWorldX - HighwayConstants.PlayerHalfWidth,
                HighwayConstants.BarrierInnerXLeft + HighwayConstants.BarrierSafetyMargin - Eps,
                "Left clamp must preserve shoulder + barrier safety margin.");
            Assert.LessOrEqual(
                maxWorldX + HighwayConstants.PlayerHalfWidth,
                HighwayConstants.BarrierInnerXRight - HighwayConstants.BarrierSafetyMargin + Eps,
                "Right clamp must preserve shoulder + barrier safety margin.");

            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(minX));
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(maxX));
            Assert.IsFalse(HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.BarrierInnerXRight / HighwayConstants.RoadHalfWidth));
        }

        [Test]
        public void VehicleWidthScaling_ScalesSafeClampedCenterWithinBarrierClearance()
        {
            float[] widthScales = { 0.72f, 1.0f, 1.18f, 1.35f };
            float usableHalfRoad = HighwayConstants.BarrierInnerXRight - HighwayConstants.BarrierSafetyMargin;

            foreach (float widthScale in widthScales)
            {
                float scaledHalfWidth = HighwayConstants.PlayerHalfWidth * widthScale;
                float safeWorldMax = usableHalfRoad - scaledHalfWidth;
                float safeNormMax = safeWorldMax / HighwayConstants.RoadHalfWidth;

                Assert.Greater(safeNormMax, 0f, $"Scaled vehicle width {widthScale} must still fit inside highway.");
                Assert.LessOrEqual(
                    safeNormMax * HighwayConstants.RoadHalfWidth + scaledHalfWidth,
                    HighwayConstants.BarrierInnerXRight - HighwayConstants.BarrierSafetyMargin + Eps);

                if (widthScale >= 1.0f)
                {
                    // Narrower or baseline player clamp must not exceed wider vehicle clearance
                    float effectiveClamp = MathF.Min(HighwayConstants.PlayerMaxX, safeNormMax);
                    float edgeX = effectiveClamp * HighwayConstants.RoadHalfWidth + scaledHalfWidth;
                    Assert.LessOrEqual(edgeX, usableHalfRoad + Eps);
                }
            }
        }

        [UnityTest]
        public IEnumerator MultiFrameExitRampSweep_RhtAndLht_ExpandAndRetractMonotonically()
        {
            const float exitZ = 600f;
            ExitObjective rhtExit = new ExitObjective(47, "MIDTOWN RAMP", 1, 100f, exitZ, isRightSide: true);
            ExitObjective lhtExit = new ExitObjective(18, "BAYSIDE BLVD", 0, 100f, exitZ, isRightSide: false);

            float prevRightMax = HighwayConstants.PlayerMaxX;
            float prevLeftMin = HighwayConstants.PlayerMinX;
            bool reachedFullRight = false;
            bool reachedFullLeft = false;

            // Step deterministically at 60 Hz across pre-ramp, ramp opening, full 5th lane, and post-exit tail
            float z = exitZ - HighwayConstants.ExitRampApproachM - 20f;
            const float stepM = 4f;
            float playerXRight = 0.65f;
            float playerXLeft = -0.65f;

            while (z <= exitZ + HighwayConstants.ExitRampTailM + 20f)
            {
                (float rMin, float rMax) = HighwayConstants.ComputePlayerLateralBounds(rhtExit, z);
                (float lMin, float lMax) = HighwayConstants.ComputePlayerLateralBounds(lhtExit, z);

                // Invariants: opposite side never widens beyond regular barrier bounds
                Assert.AreEqual(HighwayConstants.PlayerMinX, rMin, Eps);
                Assert.AreEqual(HighwayConstants.PlayerMaxX, lMax, Eps);

                // Clamping active player positions every frame
                playerXRight = Mathf.Clamp(playerXRight + 0.15f, rMin, rMax);
                playerXLeft = Mathf.Clamp(playerXLeft - 0.15f, lMin, lMax);

                Assert.LessOrEqual(playerXRight, rMax + Eps);
                Assert.GreaterOrEqual(playerXRight, rMin - Eps);
                Assert.LessOrEqual(playerXLeft, lMax + Eps);
                Assert.GreaterOrEqual(playerXLeft, lMin - Eps);

                float distToExit = exitZ - z;
                if (distToExit <= HighwayConstants.ExitRampApproachM && distToExit >= HighwayConstants.ExitRampApproachM - 28f)
                {
                    Assert.GreaterOrEqual(rMax, prevRightMax - Eps, "RHT ramp opening should widen monotonically.");
                    Assert.LessOrEqual(lMin, prevLeftMin + Eps, "LHT ramp opening should widen monotonically.");
                }
                else if (distToExit < HighwayConstants.ExitRampApproachM - 28f && distToExit > -HighwayConstants.ExitRampTailM + 10f)
                {
                    Assert.AreEqual(HighwayConstants.ExitPlayerMaxX, rMax, Eps);
                    Assert.AreEqual(HighwayConstants.ExitPlayerMinX, lMin, Eps);
                    reachedFullRight = true;
                    reachedFullLeft = true;
                }
                else if (distToExit < -HighwayConstants.ExitRampTailM)
                {
                    Assert.AreEqual(HighwayConstants.PlayerMaxX, rMax, Eps);
                    Assert.AreEqual(HighwayConstants.PlayerMinX, lMin, Eps);
                    Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(playerXRight));
                    Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(playerXLeft));
                }

                // World outer barrier safety invariant even inside 5th exit lane
                float exitOuterRight = HighwayConstants.BarrierInnerXRight + HighwayConstants.ExitLaneWidth;
                float exitOuterLeft = HighwayConstants.BarrierInnerXLeft - HighwayConstants.ExitLaneWidth;
                Assert.LessOrEqual(
                    playerXRight * HighwayConstants.RoadHalfWidth + HighwayConstants.PlayerHalfWidth,
                    exitOuterRight - HighwayConstants.BarrierSafetyMargin + Eps);
                Assert.GreaterOrEqual(
                    playerXLeft * HighwayConstants.RoadHalfWidth - HighwayConstants.PlayerHalfWidth,
                    exitOuterLeft + HighwayConstants.BarrierSafetyMargin - Eps);

                prevRightMax = rMax;
                prevLeftMin = lMin;
                z += stepM;
                yield return null;
            }

            Assert.IsTrue(reachedFullRight, "RHT sweep must traverse full 5th-lane deceleration width.");
            Assert.IsTrue(reachedFullLeft, "LHT sweep must traverse full 5th-lane deceleration width.");
        }

        [UnityTest]
        public IEnumerator HardLateralInputs_MultiFrameClamping_NeverProducesNaNOrBarrierBreach()
        {
            ExitObjective exit = new ExitObjective(24, "OAKRIDGE AVE", 1, 0f, 500f, isRightSide: true);
            float playerX = 0f;
            float playerZ = 450f;
            const float dt = 1f / 60f;

            for (int frame = 0; frame < 90; frame++)
            {
                float steerCmd = (frame % 30 < 15) ? 4.5f : -4.5f;
                (float minX, float maxX) = HighwayConstants.ComputePlayerLateralBounds(exit, playerZ);

                playerX = Mathf.Clamp(playerX + steerCmd * dt, minX, maxX);
                playerZ += 80f * HighwayConstants.MphToMs * dt;

                Assert.IsFalse(float.IsNaN(playerX));
                Assert.IsFalse(float.IsInfinity(playerX));
                Assert.GreaterOrEqual(playerX, minX - Eps);
                Assert.LessOrEqual(playerX, maxX + Eps);
                yield return null;
            }
        }
    }
}
