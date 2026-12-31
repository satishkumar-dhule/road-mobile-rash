using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class ProgressionEconomyTests
    {
        private const float Eps = 1e-4f;

        [Test]
        public void GetUpgradeCost_ReturnsExpectedCostsAndZeroOutOfBounds()
        {
            Assert.AreEqual(5, ProgressionEconomy.MaxUpgradeLevel);
            Assert.AreEqual(350, ProgressionEconomy.GetUpgradeCost(0));
            Assert.AreEqual(700, ProgressionEconomy.GetUpgradeCost(1));
            Assert.AreEqual(1250, ProgressionEconomy.GetUpgradeCost(2));
            Assert.AreEqual(2100, ProgressionEconomy.GetUpgradeCost(3));
            Assert.AreEqual(3200, ProgressionEconomy.GetUpgradeCost(4));

            Assert.AreEqual(0, ProgressionEconomy.GetUpgradeCost(-1));
            Assert.AreEqual(0, ProgressionEconomy.GetUpgradeCost(5));
            Assert.AreEqual(0, ProgressionEconomy.GetUpgradeCost(99));
        }

        [Test]
        public void EffectivePrize_AppliesFactorFloorAndRoundsDownToFifty()
        {
            Assert.AreEqual(400, ProgressionEconomy.EffectivePrize(-100));
            Assert.AreEqual(400, ProgressionEconomy.EffectivePrize(0));
            Assert.AreEqual(400, ProgressionEconomy.EffectivePrize(500));
            Assert.AreEqual(500, ProgressionEconomy.EffectivePrize(1000));
            Assert.AreEqual(1000, ProgressionEconomy.EffectivePrize(2000));
            Assert.AreEqual(1550, ProgressionEconomy.EffectivePrize(3000));
        }

        [Test]
        public void GetPayoutMultiplier_CombinesDifficultyOperatorAndEventMultipliers()
        {
            RashDifficulty[] diffs =
            {
                RashDifficulty.Chill,
                RashDifficulty.Street,
                RashDifficulty.Overdrive,
                RashDifficulty.Cyber,
                RashDifficulty.Nightmare
            };

            for (int i = 0; i < diffs.Length; i++)
            {
                RashDifficulty d = diffs[i];
                float expected = ProgressionEconomy.GetDifficultyStats(d).PayoutMult * 1.25f * 1.50f;
                Assert.AreEqual(expected, ProgressionEconomy.GetPayoutMultiplier(d, 1.25f, 1.50f), Eps);
                Assert.AreEqual(DifficultyStats.For(d).PayoutMult, ProgressionEconomy.GetPayoutMultiplier(d), Eps);
            }
        }

        [Test]
        public void ComputeRacePrize_IncludesMultipliersAndFlatBonuses()
        {
            Assert.AreEqual(1000, ProgressionEconomy.ComputeRacePrize(1000, RashDifficulty.Street));
            Assert.AreEqual(850, ProgressionEconomy.ComputeRacePrize(1000, RashDifficulty.Chill));
            Assert.AreEqual(
                (int)(1000 * 1.2f * 2.35f) + 300 + 500,
                ProgressionEconomy.ComputeRacePrize(1000, RashDifficulty.Nightmare, 1.2f, 300, 500));
        }

        [Test]
        public void GetLeagueForRating_MatchesExactTierThresholds()
        {
            Assert.AreEqual(RankedLeague.Rookie, ProgressionEconomy.GetLeagueForRating(-50));
            Assert.AreEqual(RankedLeague.Rookie, ProgressionEconomy.GetLeagueForRating(0));
            Assert.AreEqual(RankedLeague.Rookie, ProgressionEconomy.GetLeagueForRating(599));
            Assert.AreEqual(RankedLeague.Street, ProgressionEconomy.GetLeagueForRating(600));
            Assert.AreEqual(RankedLeague.Street, ProgressionEconomy.GetLeagueForRating(1399));
            Assert.AreEqual(RankedLeague.Pro, ProgressionEconomy.GetLeagueForRating(1400));
            Assert.AreEqual(RankedLeague.Pro, ProgressionEconomy.GetLeagueForRating(2599));
            Assert.AreEqual(RankedLeague.Elite, ProgressionEconomy.GetLeagueForRating(2600));
            Assert.AreEqual(RankedLeague.Elite, ProgressionEconomy.GetLeagueForRating(4199));
            Assert.AreEqual(RankedLeague.ApexLegend, ProgressionEconomy.GetLeagueForRating(4200));
            Assert.AreEqual(RankedLeague.ApexLegend, ProgressionEconomy.GetLeagueForRating(9999));
        }

        [Test]
        public void SpeedConversions_RoundTripAndDisplaySpeedMatchesUnits()
        {
            float[] samples = { 0f, 30f, 65f, 120.5f, 210f };
            for (int i = 0; i < samples.Length; i++)
            {
                float mph = samples[i];
                float kmph = ProgressionEconomy.MphToKmph(mph);
                Assert.AreEqual(mph * ProgressionEconomy.KmphPerMph, kmph, Eps);
                Assert.AreEqual(mph, ProgressionEconomy.KmphToMph(kmph), 1e-3f);
                Assert.AreEqual(mph * HighwayConstants.MphToMs, ProgressionEconomy.MphToMs(mph), Eps);
            }

            Assert.AreEqual(100, ProgressionEconomy.DisplaySpeed(100.9f, usesMph: true));
            Assert.AreEqual((int)(100.9f * ProgressionEconomy.KmphPerMph), ProgressionEconomy.DisplaySpeed(100.9f, usesMph: false));
            Assert.AreEqual(0, ProgressionEconomy.DisplaySpeed(0f, usesMph: false));
        }
    }
}
