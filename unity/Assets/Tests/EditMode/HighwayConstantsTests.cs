using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class HighwayConstantsTests
    {
        private const float Eps = 1e-4f;

        [Test]
        public void RoadGeometry_MatchesFourLaneSpec()
        {
            Assert.AreEqual(4, HighwayConstants.LaneCount);
            Assert.AreEqual(3.55f, HighwayConstants.LaneWidth, Eps);
            Assert.AreEqual(7.10f, HighwayConstants.RoadHalfWidth, Eps);
            Assert.AreEqual(4, HighwayConstants.LaneCentersNorm.Length);

            for (int i = 1; i < HighwayConstants.LaneCentersNorm.Length; i++)
            {
                Assert.Greater(HighwayConstants.LaneCentersNorm[i], HighwayConstants.LaneCentersNorm[i - 1]);
            }
        }

        [Test]
        public void BarrierOffsets_AreSymmetricAroundRoadEdge()
        {
            float expectedInner = HighwayConstants.RoadHalfWidth + HighwayConstants.ShoulderWidth;
            Assert.AreEqual(0.65f, HighwayConstants.ShoulderWidth, Eps);
            Assert.AreEqual(-expectedInner, HighwayConstants.BarrierInnerXLeft, Eps);
            Assert.AreEqual(expectedInner, HighwayConstants.BarrierInnerXRight, Eps);
            Assert.Greater(HighwayConstants.BarrierCenterOffset, HighwayConstants.BarrierInnerXRight);
            Assert.AreEqual(expectedInner + 0.36f, HighwayConstants.BarrierCenterOffset, Eps);
        }

        [Test]
        public void PlayerBounds_MatchNormalizedWorldLimitsAndExitExpansion()
        {
            Assert.AreEqual(-HighwayConstants.PlayerMaxWorldX, HighwayConstants.PlayerMinWorldX, Eps);
            Assert.AreEqual(
                HighwayConstants.PlayerMinWorldX / HighwayConstants.RoadHalfWidth,
                HighwayConstants.PlayerMinX,
                Eps);
            Assert.AreEqual(
                HighwayConstants.PlayerMaxWorldX / HighwayConstants.RoadHalfWidth,
                HighwayConstants.PlayerMaxX,
                Eps);

            float expectedExitMaxWorld =
                HighwayConstants.BarrierInnerXRight
                + HighwayConstants.ExitLaneWidth
                - HighwayConstants.PlayerHalfWidth
                - HighwayConstants.BarrierSafetyMargin;
            Assert.AreEqual(expectedExitMaxWorld, HighwayConstants.ExitPlayerMaxWorldX, Eps);
            Assert.AreEqual(
                expectedExitMaxWorld / HighwayConstants.RoadHalfWidth,
                HighwayConstants.ExitPlayerMaxX,
                Eps);
            Assert.AreEqual(-HighwayConstants.ExitPlayerMaxX, HighwayConstants.ExitPlayerMinX, Eps);
            Assert.Greater(HighwayConstants.ExitPlayerMaxX, HighwayConstants.PlayerMaxX);
        }

        [Test]
        public void ComputePlayerLateralBounds_NoExitOrOutsideWindow_ReturnsRegularBounds()
        {
            (float minNull, float maxNull) = HighwayConstants.ComputePlayerLateralBounds(null, 500f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minNull, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxNull, Eps);

            ExitObjective rightExit = new ExitObjective(47, "MIDTOWN RAMP", 1, 0f, 1000f, true);

            // Far before approach window (dist > 120m)
            (float minBefore, float maxBefore) = HighwayConstants.ComputePlayerLateralBounds(rightExit, 879.5f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minBefore, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxBefore, Eps);

            // Past tail window (dist < -20m)
            (float minAfter, float maxAfter) = HighwayConstants.ComputePlayerLateralBounds(rightExit, 1020.5f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minAfter, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxAfter, Eps);
        }

        [Test]
        public void ComputePlayerLateralBounds_RhtExit_ExpandsRightSideOnly()
        {
            ExitObjective rightExit = new ExitObjective(18, "BAYSIDE BLVD", 1, 480f, 1000f, true);

            // Halfway into the 28m opening taper (dist = 106m -> taper = 0.5)
            (float minTaper, float maxTaper) = HighwayConstants.ComputePlayerLateralBounds(rightExit, 894f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minTaper, Eps);
            float expectedHalf = HighwayConstants.PlayerMaxX
                + (HighwayConstants.ExitPlayerMaxX - HighwayConstants.PlayerMaxX) * 0.5f;
            Assert.AreEqual(expectedHalf, maxTaper, Eps);

            // Full 5th-lane opening (dist = 40m)
            (float minFull, float maxFull) = HighwayConstants.ComputePlayerLateralBounds(rightExit, 960f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minFull, Eps);
            Assert.AreEqual(HighwayConstants.ExitPlayerMaxX, maxFull, Eps);

            // Halfway through the 10m tail closing taper (dist = -15m -> taper = 0.5)
            (float minTail, float maxTail) = HighwayConstants.ComputePlayerLateralBounds(rightExit, 1015f);
            Assert.AreEqual(HighwayConstants.PlayerMinX, minTail, Eps);
            Assert.AreEqual(expectedHalf, maxTail, Eps);
        }

        [Test]
        public void ComputePlayerLateralBounds_LhtExit_ExpandsLeftSideOnly()
        {
            ExitObjective leftExit = new ExitObjective(24, "HARBOR LOOP", 0, 480f, 1000f, false);

            // Halfway into the 28m opening taper (dist = 106m -> taper = 0.5)
            (float minTaper, float maxTaper) = HighwayConstants.ComputePlayerLateralBounds(leftExit, 894f);
            float expectedHalf = HighwayConstants.PlayerMinX
                + (HighwayConstants.ExitPlayerMinX - HighwayConstants.PlayerMinX) * 0.5f;
            Assert.AreEqual(expectedHalf, minTaper, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxTaper, Eps);

            // Full 5th-lane opening (dist = 0m)
            (float minFull, float maxFull) = HighwayConstants.ComputePlayerLateralBounds(leftExit, 1000f);
            Assert.AreEqual(HighwayConstants.ExitPlayerMinX, minFull, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxFull, Eps);

            // Halfway through the 10m tail closing taper (dist = -15m -> taper = 0.5)
            (float minTail, float maxTail) = HighwayConstants.ComputePlayerLateralBounds(leftExit, 1015f);
            Assert.AreEqual(expectedHalf, minTail, Eps);
            Assert.AreEqual(HighwayConstants.PlayerMaxX, maxTail, Eps);
        }

        [Test]
        public void IsStrictlyInsideBarriers_ValidatesLaneCentersAndRejectsOutOfBounds()
        {
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(0f));
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.PlayerMinX));
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.PlayerMaxX));

            for (int i = 0; i < HighwayConstants.LaneCentersNorm.Length; i++)
            {
                Assert.IsTrue(
                    HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.LaneCentersNorm[i]),
                    $"Lane {i} center should be inside barriers");
            }

            float maxLegalNorm = (HighwayConstants.BarrierInnerXRight
                - HighwayConstants.BarrierSafetyMargin
                - HighwayConstants.PlayerHalfWidth) / HighwayConstants.RoadHalfWidth;
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(maxLegalNorm));
            Assert.IsTrue(HighwayConstants.IsStrictlyInsideBarriers(-maxLegalNorm));

            Assert.IsFalse(HighwayConstants.IsStrictlyInsideBarriers(maxLegalNorm + 0.02f));
            Assert.IsFalse(HighwayConstants.IsStrictlyInsideBarriers(-maxLegalNorm - 0.02f));
            Assert.IsFalse(HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.ExitPlayerMaxX));
            Assert.IsFalse(HighwayConstants.IsStrictlyInsideBarriers(HighwayConstants.ExitPlayerMinX));
        }

        [Test]
        public void NearestLaneIndex_MapsCentersMidpointsAndClampsExtremes()
        {
            float[] lanes = HighwayConstants.LaneCentersNorm;
            for (int i = 0; i < lanes.Length; i++)
            {
                Assert.AreEqual(i, HighwayConstants.NearestLaneIndex(lanes[i]));
            }

            Assert.AreEqual(0, HighwayConstants.NearestLaneIndex(-5.0f));
            Assert.AreEqual(3, HighwayConstants.NearestLaneIndex(5.0f));
            Assert.AreEqual(1, HighwayConstants.NearestLaneIndex(-0.10f));
            Assert.AreEqual(2, HighwayConstants.NearestLaneIndex(0.10f));
            Assert.AreEqual(0, HighwayConstants.NearestLaneIndex(-0.50f));
            Assert.AreEqual(3, HighwayConstants.NearestLaneIndex(0.50f));
        }

        [Test]
        public void SimulationConstants_HaveConsistentBounds()
        {
            Assert.AreEqual(7, HighwayConstants.TrafficPoolCapacity);
            Assert.AreEqual(3, HighwayConstants.PolicePoolCapacity);
            Assert.AreEqual(2400f, HighwayConstants.LapLengthM, Eps);
            Assert.Less(HighwayConstants.PoliceBustRangeM, HighwayConstants.PoliceBustEscapeM);
            Assert.Less(HighwayConstants.PoliceBustSpeedThresholdMph, HighwayConstants.PoliceEscapeSpeedMph);
            Assert.AreEqual(0.44704f, HighwayConstants.MphToMs, 1e-5f);
        }
    }
}
