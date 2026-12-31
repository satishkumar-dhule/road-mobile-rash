using System;

namespace SignalTrap.Core
{
    /// <summary>
    /// Single source of truth for Signal Trap 4-lane highway geometry, vehicle collision bounds,
    /// and barrier-clamped lateral player movement (Unity coordinates: +Z forward, +X right, meters).
    /// </summary>
    public static class HighwayConstants
    {
        public const int LaneCount = 4;
        public const float LaneWidth = 3.55f;

        // Total playable 4-lane asphalt half-width = (4 * 3.55) / 2 = 7.10m
        public const float RoadHalfWidth = (LaneCount * LaneWidth) * 0.5f;

        // Concrete shoulder margin outside the solid white edge stripe
        public const float ShoulderWidth = 0.65f;

        // Inner collision faces of the left & right concrete Jersey barriers (world meters)
        public const float BarrierInnerXLeft = -(RoadHalfWidth + ShoulderWidth);  // -7.75m
        public const float BarrierInnerXRight = RoadHalfWidth + ShoulderWidth;    // +7.75m
        public const float BarrierCenterOffset = RoadHalfWidth + ShoulderWidth + 0.36f; // 8.11m

        // Sculpted sedan half-width (wheel outer face = 0.98m track + 0.22m half-tire = 1.20m)
        public const float PlayerHalfWidth = 1.20f;
        public const float BarrierSafetyMargin = 0.15f;

        // Clamp player center at ±4.77m so leftmost/rightmost wheels stay clear of edge lines
        public const float PlayerMinWorldX = -4.77f;
        public const float PlayerMaxWorldX = 4.77f;

        // Normalized [-1..1] highway coordinates used by physics & simulation
        public const float PlayerMinX = PlayerMinWorldX / RoadHalfWidth; // -0.671831f
        public const float PlayerMaxX = PlayerMaxWorldX / RoadHalfWidth; // +0.671831f

        // 5th Exit Deceleration Lane widening & approach window (opens from 120m down to -20m)
        public const float ExitLaneWidth = 4.20f;
        public const float ExitRampApproachM = 120f;
        public const float ExitRampTailM = 20f;
        public const float ExitPlayerMaxWorldX =
            BarrierInnerXRight + ExitLaneWidth - PlayerHalfWidth - BarrierSafetyMargin;
        public const float ExitPlayerMaxX = ExitPlayerMaxWorldX / RoadHalfWidth;
        public const float ExitPlayerMinX = -ExitPlayerMaxX;

        // Exact centerlines of the 4 one-way highway lanes strictly inside clamped tire bounds
        public static readonly float[] LaneCentersNorm = { -0.65f, -0.22f, 0.22f, 0.65f };

        // Traffic object pool & simulation timing guards
        public const int TrafficPoolCapacity = 7;
        public const float FrameOneMinSpawnM = 15f;
        public const float FrameOneMaxSpawnM = 140f;
        public const float MaxClampDt = 0.05f;

        // Closed scenic highway loop, Laps, Bypass Exits & Highway Powerup Pills
        public const float LapLengthM = 2400f;
        public const int DefaultTotalLaps = 3;
        public const int SectorsPerLap = 3;
        public const float BypassLoopTimeBonusM = 180f;
        public const float RerouteBannerSec = 1.60f;
        public const int NitroPickupCapacity = 6;
        public const float NitroPickupRefill = 0.38f;
        public const float HealthPickupFraction = 0.35f;
        public const float StealthPillGraceSec = 6.0f;
        public const float NitroTopSpeedBonusMph = 35f;

        // Player Integrity / Damage & Slow-Mo Wreck Sequence
        public const float WreckedSlowmoSec = 1.80f;
        public const int SideSwipeSelfDamageMax = 4;
        public const float DamageSmokeLightPct = 0.60f;
        public const float DamageSmokeHeavyPct = 0.30f;

        // 3-Level Heat Meter, Police Interceptor Pool & Busted Mechanic
        public const int PolicePoolCapacity = 3;
        public const float HeatSpeedThresholdMph = 75f;
        public const float PoliceBustRangeM = 7.0f;
        public const float PoliceBustEscapeM = 12.0f;
        public const float PoliceBustSpeedThresholdMph = 20f;
        public const float PoliceEscapeSpeedMph = 25f;
        public const float PoliceBustFillSec = 2.50f;
        public const float PoliceBustDrainSec = 1.15f;
        public const float BustedSlowmoSec = 1.60f;
        public const int PoliceTakedownBonusCash = 500;
        public const int PoliceEvadedBonusCash = 300;

        // Velocity unit conversion (miles/hour -> meters/second)
        public const float MphToMs = 0.44704f;

        /// <summary>
        /// Computes the active (minX, maxX) normalized lateral bounds for the player sedan.
        /// Expands smoothly into the 5th deceleration lane across the 120m..-20m exit ramp opening.
        /// </summary>
        public static (float minX, float maxX) ComputePlayerLateralBounds(
            ExitObjective? exitObjective,
            float playerZ)
        {
            if (!exitObjective.HasValue)
            {
                return (PlayerMinX, PlayerMaxX);
            }

            ExitObjective exit = exitObjective.Value;
            float distToExit = exit.ExitZ - playerZ;
            if (distToExit < -ExitRampTailM || distToExit > ExitRampApproachM)
            {
                return (PlayerMinX, PlayerMaxX);
            }

            float taper;
            if (distToExit > ExitRampApproachM - 28f)
            {
                taper = Math.Clamp((ExitRampApproachM - distToExit) / 28f, 0f, 1f);
            }
            else if (distToExit < -ExitRampTailM + 10f)
            {
                taper = Math.Clamp((distToExit + ExitRampTailM) / 10f, 0f, 1f);
            }
            else
            {
                taper = 1f;
            }

            if (exit.IsRightSide)
            {
                float maxRight = PlayerMaxX + (ExitPlayerMaxX - PlayerMaxX) * taper;
                return (PlayerMinX, maxRight);
            }

            float minLeft = PlayerMinX + (ExitPlayerMinX - PlayerMinX) * taper;
            return (minLeft, PlayerMaxX);
        }

        /// <summary>Returns true if a vehicle centered at normalized X stays strictly inside the barriers.</summary>
        public static bool IsStrictlyInsideBarriers(float normX)
        {
            float worldX = normX * RoadHalfWidth;
            return (worldX - PlayerHalfWidth) >= BarrierInnerXLeft + BarrierSafetyMargin - 1e-4f
                && (worldX + PlayerHalfWidth) <= BarrierInnerXRight - BarrierSafetyMargin + 1e-4f;
        }

        /// <summary>Maps a normalized X coordinate to the nearest 4-lane index (0..3).</summary>
        public static int NearestLaneIndex(float normX)
        {
            int best = 0;
            float bestDist = float.MaxValue;
            for (int i = 0; i < LaneCentersNorm.Length; i++)
            {
                float d = MathF.Abs(normX - LaneCentersNorm[i]);
                if (d < bestDist)
                {
                    bestDist = d;
                    best = i;
                }
            }
            return best;
        }
    }
}
