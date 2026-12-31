namespace SignalTrap.Core
{
    public enum RankedLeague
    {
        Rookie,
        Street,
        Pro,
        Elite,
        ApexLegend
    }

    public enum PaintFinishType
    {
        Stock,
        Metallic,
        MatteStealth,
        ChromePrism,
        Iridescent
    }

    public enum ContractKind
    {
        BaitTrap,
        CleanMerge,
        NearMiss,
        Takedowns,
        RaceWins,
        PoliceEvade
    }

    public enum RoadPassRewardKind
    {
        Cash,
        Tokens,
        Paint,
        Underglow,
        NitroFlame
    }

    public enum StoreProductKind
    {
        StarterBundle,
        VipProPass,
        RoadPassElite,
        TokenPack
    }

    public enum RewardedPlacement
    {
        DailySupplyDrop,
        PostRaceDoubleCash,
        SecondChanceRepair
    }

    public readonly struct RankedLeagueMeta
    {
        public readonly string Title;
        public readonly int MinRating;
        public readonly uint AccentHex;
        public readonly int WeeklyTokenBonus;

        public RankedLeagueMeta(string title, int minRating, uint accentHex, int weeklyTokenBonus)
        {
            Title = title;
            MinRating = minRating;
            AccentHex = accentHex;
            WeeklyTokenBonus = weeklyTokenBonus;
        }
    }

    public readonly struct PaintFinishMeta
    {
        public readonly string Label;
        public readonly float MetallicBoost;
        public readonly float SheenBoost;

        public PaintFinishMeta(string label, float metallicBoost, float sheenBoost)
        {
            Label = label;
            MetallicBoost = metallicBoost;
            SheenBoost = sheenBoost;
        }
    }

    public readonly struct ContractMeta
    {
        public readonly string Title;
        public readonly string Description;
        public readonly int Target;
        public readonly int RewardCash;
        public readonly int RewardTokens;
        public readonly int RewardPassXp;

        public ContractMeta(
            string title,
            string description,
            int target,
            int rewardCash,
            int rewardTokens,
            int rewardPassXp)
        {
            Title = title;
            Description = description;
            Target = target;
            RewardCash = rewardCash;
            RewardTokens = rewardTokens;
            RewardPassXp = rewardPassXp;
        }
    }

    public readonly struct MissionContract
    {
        public readonly ContractKind Kind;
        public readonly int Progress;
        public readonly bool Claimed;

        public MissionContract(ContractKind kind, int progress = 0, bool claimed = false)
        {
            Kind = kind;
            Progress = progress;
            Claimed = claimed;
        }

        public bool IsComplete => Progress >= Kind.GetMeta().Target;
        public bool IsClaimable => IsComplete && !Claimed;

        public MissionContract WithProgress(int progress) => new MissionContract(Kind, progress, Claimed);
        public MissionContract WithClaimed(bool claimed) => new MissionContract(Kind, Progress, claimed);
    }

    public readonly struct PurchaseReceipt
    {
        public readonly bool Success;
        public readonly string ProductId;
        public readonly string TransactionId;
        public readonly string Message;

        public PurchaseReceipt(bool success, string productId, string transactionId, string message)
        {
            Success = success;
            ProductId = productId ?? string.Empty;
            TransactionId = transactionId ?? string.Empty;
            Message = message ?? string.Empty;
        }
    }

    public static class MonetizationExtensions
    {
        public static RankedLeagueMeta GetMeta(this RankedLeague league) => league switch
        {
            RankedLeague.Rookie => new RankedLeagueMeta("ROOKIE", 0, 0xFF9AA4B2u, 2),
            RankedLeague.Street => new RankedLeagueMeta("STREET", 600, 0xFF49C6FFu, 4),
            RankedLeague.Pro => new RankedLeagueMeta("PRO", 1400, 0xFF34D399u, 7),
            RankedLeague.Elite => new RankedLeagueMeta("ELITE", 2600, 0xFFFF9E2Cu, 12),
            RankedLeague.ApexLegend => new RankedLeagueMeta("APEX LEGEND", 4200, 0xFFFF3D68u, 20),
            _ => new RankedLeagueMeta("ROOKIE", 0, 0xFF9AA4B2u, 2)
        };

        public static PaintFinishMeta GetMeta(this PaintFinishType finish) => finish switch
        {
            PaintFinishType.Stock => new PaintFinishMeta("FACTORY", 0.15f, 0.20f),
            PaintFinishType.Metallic => new PaintFinishMeta("METALLIC", 0.45f, 0.42f),
            PaintFinishType.MatteStealth => new PaintFinishMeta("MATTE", 0.05f, 0.08f),
            PaintFinishType.ChromePrism => new PaintFinishMeta("CHROME", 0.85f, 0.78f),
            PaintFinishType.Iridescent => new PaintFinishMeta("PRISM", 0.70f, 0.68f),
            _ => new PaintFinishMeta("FACTORY", 0.15f, 0.20f)
        };

        public static ContractMeta GetMeta(this ContractKind kind) => kind switch
        {
            ContractKind.BaitTrap => new ContractMeta(
                "SIGNAL BAITER",
                "Bait lane blockers out of your lane with turn signals",
                6, 900, 3, 120),
            ContractKind.CleanMerge => new ContractMeta(
                "APEX DRIVER",
                "Execute clean signaled lane merges in traffic",
                10, 850, 3, 110),
            ContractKind.NearMiss => new ContractMeta(
                "RAZOR EDGE",
                "Thread close near-misses past highway traffic",
                14, 1000, 4, 130),
            ContractKind.Takedowns => new ContractMeta(
                "HEAVY METAL",
                "Side-ram or smash rival racers & road interceptors",
                4, 1250, 5, 150),
            ContractKind.RaceWins => new ContractMeta(
                "PODIUM HUNTER",
                "Score Top-2 finishes on any circuit",
                2, 1500, 6, 170),
            ContractKind.PoliceEvade => new ContractMeta(
                "GHOST PROTOCOL",
                "Evade active Police Interceptor pursuits",
                2, 1150, 4, 140),
            _ => new ContractMeta(
                "SIGNAL BAITER",
                "Bait lane blockers out of your lane with turn signals",
                6, 900, 3, 120)
        };
    }
}
