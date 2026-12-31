using System;

namespace SignalTrap.Core
{
    /// <summary>
    /// Progression economy, payout multipliers, ranked league lookup, difficulty stats,
    /// and speed unit conversion helpers matching the Kotlin domain rules.
    /// </summary>
    public static class ProgressionEconomy
    {
        public const int MaxUpgradeLevel = 5;
        public const float KmphPerMph = 1.60934f;

        public static readonly int[] UpgradeCosts = { 350, 700, 1250, 2100, 3200 };

        public static int GetUpgradeCost(int currentLevel)
        {
            if (currentLevel < 0 || currentLevel >= UpgradeCosts.Length)
            {
                return 0;
            }
            return UpgradeCosts[currentLevel];
        }

        public static int EffectivePrize(int rawRewardFirst) =>
            Math.Max(400, ((int)(rawRewardFirst * 0.52f) / 50) * 50);

        public static float GetPayoutMultiplier(
            RashDifficulty difficulty,
            float operatorCashMult = 1.0f,
            float eventCashMult = 1.0f) =>
            difficulty.GetStats().PayoutMult * operatorCashMult * eventCashMult;

        public static int ComputeRacePrize(
            int basePrize,
            RashDifficulty difficulty,
            float operatorCashMult = 1.0f,
            int streakBonus = 0,
            int bossBonus = 0) =>
            (int)(basePrize * operatorCashMult * difficulty.GetStats().PayoutMult) + streakBonus + bossBonus;

        public static RankedLeague GetLeagueForRating(int rating)
        {
            if (rating >= 4200) return RankedLeague.ApexLegend;
            if (rating >= 2600) return RankedLeague.Elite;
            if (rating >= 1400) return RankedLeague.Pro;
            if (rating >= 600) return RankedLeague.Street;
            return RankedLeague.Rookie;
        }

        public static DifficultyStats GetDifficultyStats(RashDifficulty difficulty) =>
            DifficultyStats.For(difficulty);

        public static float MphToKmph(float mph) => mph * KmphPerMph;

        public static float KmphToMph(float kmph) => kmph / KmphPerMph;

        public static float MphToMs(float mph) => mph * HighwayConstants.MphToMs;

        public static int DisplaySpeed(float mph, bool usesMph) =>
            usesMph ? (int)mph : (int)(mph * KmphPerMph);
    }
}
