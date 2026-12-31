using System;
using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class MonetizationPortsTests
    {
        [Test]
        public void LocalStorefrontBillingPort_ValidatesNullAndGeneratesUniqueReceipts()
        {
            LocalStorefrontBillingPort port = new LocalStorefrontBillingPort();
            Assert.Throws<ArgumentNullException>(() => port.Purchase(null));

            StoreProductDto productA = new StoreProductDto { id = "vip_pass", title = "VIP PRO PASS" };
            StoreProductDto productB = new StoreProductDto { id = "starter", title = "STARTER PACK" };

            PurchaseReceipt r1 = port.Purchase(productA);
            PurchaseReceipt r2 = port.Purchase(productB);

            Assert.IsTrue(r1.Success);
            Assert.AreEqual("vip_pass", r1.ProductId);
            Assert.AreEqual("LOCAL-APEX-1001", r1.TransactionId);
            Assert.AreEqual("VIP PRO PASS ACTIVATED", r1.Message);

            Assert.IsTrue(r2.Success);
            Assert.AreEqual("starter", r2.ProductId);
            Assert.AreEqual("LOCAL-APEX-1002", r2.TransactionId);
            Assert.AreEqual("STARTER PACK ACTIVATED", r2.Message);
            Assert.AreNotEqual(r1.TransactionId, r2.TransactionId);
        }

        [Test]
        public void PurchaseReceipt_CoalescesNullStringsToEmpty()
        {
            PurchaseReceipt receipt = new PurchaseReceipt(false, null, null, null);
            Assert.IsFalse(receipt.Success);
            Assert.AreEqual(string.Empty, receipt.ProductId);
            Assert.AreEqual(string.Empty, receipt.TransactionId);
            Assert.AreEqual(string.Empty, receipt.Message);
        }

        [Test]
        public void LocalRewardedOfferPort_AllowsAndGrantsAllPlacements()
        {
            LocalRewardedOfferPort port = new LocalRewardedOfferPort();
            RewardedPlacement[] placements =
            {
                RewardedPlacement.DailySupplyDrop,
                RewardedPlacement.PostRaceDoubleCash,
                RewardedPlacement.SecondChanceRepair
            };

            for (int i = 0; i < placements.Length; i++)
            {
                Assert.IsTrue(port.CanClaim(placements[i]));
                Assert.IsTrue(port.GrantOffer(placements[i]));
            }
        }

        [Test]
        public void MonetizationExtensions_RankedLeagueMeta_MatchesThresholdsAndBonusOrdering()
        {
            RankedLeague[] leagues =
            {
                RankedLeague.Rookie,
                RankedLeague.Street,
                RankedLeague.Pro,
                RankedLeague.Elite,
                RankedLeague.ApexLegend
            };

            int prevMin = -1;
            int prevBonus = 0;
            for (int i = 0; i < leagues.Length; i++)
            {
                RankedLeagueMeta meta = leagues[i].GetMeta();
                Assert.IsNotEmpty(meta.Title);
                Assert.AreNotEqual(0u, meta.AccentHex);
                Assert.Greater(meta.MinRating, prevMin);
                Assert.Greater(meta.WeeklyTokenBonus, prevBonus);
                Assert.AreEqual(leagues[i], ProgressionEconomy.GetLeagueForRating(meta.MinRating));
                prevMin = meta.MinRating;
                prevBonus = meta.WeeklyTokenBonus;
            }

            RankedLeagueMeta fallback = ((RankedLeague)999).GetMeta();
            Assert.AreEqual("ROOKIE", fallback.Title);
        }

        [Test]
        public void MonetizationExtensions_PaintFinishAndContractMeta_AreValidWithFallbacks()
        {
            PaintFinishType[] finishes =
            {
                PaintFinishType.Stock,
                PaintFinishType.Metallic,
                PaintFinishType.MatteStealth,
                PaintFinishType.ChromePrism,
                PaintFinishType.Iridescent
            };

            for (int i = 0; i < finishes.Length; i++)
            {
                PaintFinishMeta meta = finishes[i].GetMeta();
                Assert.IsNotEmpty(meta.Label);
                Assert.GreaterOrEqual(meta.MetallicBoost, 0f);
                Assert.LessOrEqual(meta.MetallicBoost, 1f);
                Assert.GreaterOrEqual(meta.SheenBoost, 0f);
                Assert.LessOrEqual(meta.SheenBoost, 1f);
            }
            Assert.AreEqual("FACTORY", ((PaintFinishType)999).GetMeta().Label);

            ContractKind[] kinds =
            {
                ContractKind.BaitTrap,
                ContractKind.CleanMerge,
                ContractKind.NearMiss,
                ContractKind.Takedowns,
                ContractKind.RaceWins,
                ContractKind.PoliceEvade
            };

            for (int i = 0; i < kinds.Length; i++)
            {
                ContractMeta meta = kinds[i].GetMeta();
                Assert.IsNotEmpty(meta.Title);
                Assert.IsNotEmpty(meta.Description);
                Assert.Greater(meta.Target, 0);
                Assert.Greater(meta.RewardCash, 0);
                Assert.Greater(meta.RewardTokens, 0);
                Assert.Greater(meta.RewardPassXp, 0);
            }
            Assert.AreEqual("SIGNAL BAITER", ((ContractKind)999).GetMeta().Title);
        }

        [Test]
        public void MissionContract_TracksCompletionAndClaimState()
        {
            int target = ContractKind.BaitTrap.GetMeta().Target;
            MissionContract contract = new MissionContract(ContractKind.BaitTrap, 0, false);
            Assert.IsFalse(contract.IsComplete);
            Assert.IsFalse(contract.IsClaimable);

            MissionContract partial = contract.WithProgress(target - 1);
            Assert.IsFalse(partial.IsComplete);
            Assert.IsFalse(partial.IsClaimable);

            MissionContract done = partial.WithProgress(target);
            Assert.IsTrue(done.IsComplete);
            Assert.IsTrue(done.IsClaimable);

            MissionContract claimed = done.WithClaimed(true);
            Assert.IsTrue(claimed.IsComplete);
            Assert.IsFalse(claimed.IsClaimable);
        }
    }
}
