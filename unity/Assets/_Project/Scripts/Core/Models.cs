using System;

namespace SignalTrap.Core
{
    public enum SignalDirection
    {
        None = 0,
        Left = -1,
        Right = 1
    }

    public enum PettyAiState
    {
        Cruising,
        SignalTriggered,
        SpeedMatchBlock,
        Baited,
        Wrecked
    }

    public enum MergeQuality
    {
        CleanMerge,
        AggressiveCut,
        BaitedEscape,
        MissedExit
    }

    public enum TrafficKind
    {
        Sedan,
        Sports,
        Muscle,
        Suv,
        Pickup,
        Taxi,
        Van,
        HeavyTruck,
        Police,
        Bicycle,
        EBike
    }

    public enum PolicePursuitState
    {
        Intercept,
        FlankAndBox,
        Wrecked,
        Evaded
    }

    public enum RashWeather
    {
        Clear,
        Dust,
        Snow,
        Rain
    }

    public enum RashDifficulty
    {
        Chill,
        Street,
        Overdrive,
        Cyber,
        Nightmare
    }

    public enum CameraPreset
    {
        LiveCam,
        DriverPov,
        SpeedCam,
        ArcadeChase
    }

    public enum QualityTier
    {
        Low,
        Balanced,
        UltraLive
    }

    public enum RouteBranch
    {
        Main,
        Left,
        Right
    }

    public enum PickupKind
    {
        Nitro,
        Health,
        LosePolice
    }

    public enum RoadHazardKind
    {
        Pothole,
        Cattle,
        Pedestrian,
        Landslide,
        Barricade,
        TrafficSignal,
        OilSlick,
        SpeedBreaker,
        WaterPuddle,
        RoadworkZone,
        DogPack,
        StuntRamp,
        ChicaneGate,
        SpikeStrip
    }

    public enum VehicleClass
    {
        Sedan,
        Coupe,
        Muscle,
        Sports,
        Hypercar,
        Suv,
        Pickup,
        Van,
        Taxi,
        Sportbike,
        Cruiser,
        DirtBike,
        CafeRacer,
        Interceptor,
        Trike,
        QuadAtv,
        SuperScooter,
        Bicycle,
        EBike,
        Truck
    }

    public enum EngineConfig
    {
        SingleCvt,
        Single4S,
        ParallelTwin270,
        ParallelTwin360,
        TwoStrokeTwin,
        Inline3,
        VTwin45,
        Flat6,
        V4Crossplane,
        Inline4,
        V6TwinTurbo,
        V8Crossplane,
        V10Na,
        V12Exotic,
        PedalDrive,
        ElectricHub,
        ElectricDual,
        DieselV8,
        DieselRig
    }

    public readonly struct DifficultyStats
    {
        public readonly string ShortLabel;
        public readonly float AiSpeedMult;
        public readonly float DamageMult;
        public readonly float TrafficMult;
        public readonly float CopHeatMult;
        public readonly float PayoutMult;
        public readonly int Tier;
        public readonly RgbaColor Accent;

        public DifficultyStats(
            string shortLabel,
            float aiSpeedMult,
            float damageMult,
            float trafficMult,
            float copHeatMult,
            float payoutMult,
            int tier,
            RgbaColor accent)
        {
            ShortLabel = shortLabel;
            AiSpeedMult = aiSpeedMult;
            DamageMult = damageMult;
            TrafficMult = trafficMult;
            CopHeatMult = copHeatMult;
            PayoutMult = payoutMult;
            Tier = tier;
            Accent = accent;
        }

        public static DifficultyStats For(RashDifficulty difficulty) => difficulty switch
        {
            RashDifficulty.Chill => new DifficultyStats("CHILL", 0.80f, 0.68f, 0.78f, 0.65f, 0.85f, 0, RgbaColor.FromHex(0xFF2FB377u)),
            RashDifficulty.Street => new DifficultyStats("PRO", 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1, RgbaColor.FromHex(0xFF53A9DBu)),
            RashDifficulty.Overdrive => new DifficultyStats("HARD", 1.11f, 1.24f, 1.18f, 1.28f, 1.35f, 2, RgbaColor.FromHex(0xFFE5B23Au)),
            RashDifficulty.Cyber => new DifficultyStats("ELITE", 1.21f, 1.50f, 1.30f, 1.55f, 1.75f, 3, RgbaColor.FromHex(0xFFE8741Eu)),
            RashDifficulty.Nightmare => new DifficultyStats("APEX", 1.31f, 1.85f, 1.45f, 1.85f, 2.35f, 4, RgbaColor.FromHex(0xFFD9303Eu)),
            _ => new DifficultyStats("PRO", 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1, RgbaColor.FromHex(0xFF53A9DBu))
        };
    }

    public static class ModelExtensions
    {
        public static int LaneSign(this SignalDirection dir) => (int)dir;

        public static string Label(this MergeQuality quality) => quality switch
        {
            MergeQuality.CleanMerge => "CLEAN MERGE",
            MergeQuality.AggressiveCut => "AGGRESSIVE CUT",
            MergeQuality.BaitedEscape => "BAITED ESCAPE",
            MergeQuality.MissedExit => "MISSED EXIT",
            _ => "UNKNOWN"
        };

        public static int BonusCash(this MergeQuality quality) => quality switch
        {
            MergeQuality.CleanMerge => 250,
            MergeQuality.AggressiveCut => 375,
            MergeQuality.BaitedEscape => 175,
            MergeQuality.MissedExit => -75,
            _ => 0
        };

        public static RgbaColor Accent(this MergeQuality quality) => quality switch
        {
            MergeQuality.CleanMerge => RgbaColor.FromHex(0xFF4ADE80u),
            MergeQuality.AggressiveCut => RgbaColor.FromHex(0xFFF59E0Bu),
            MergeQuality.BaitedEscape => RgbaColor.FromHex(0xFF22D3EEu),
            MergeQuality.MissedExit => RgbaColor.FromHex(0xFFF43F5Eu),
            _ => RgbaColor.FromHex(0xFFFFFFFFu)
        };

        public static DifficultyStats GetStats(this RashDifficulty difficulty) =>
            DifficultyStats.For(difficulty);
    }

    public readonly struct RgbaColor : IEquatable<RgbaColor>
    {
        public readonly byte R;
        public readonly byte G;
        public readonly byte B;
        public readonly byte A;

        public RgbaColor(byte r, byte g, byte b, byte a = 255)
        {
            R = r;
            G = g;
            B = b;
            A = a;
        }

        public static RgbaColor FromHex(uint argb)
        {
            byte a = (byte)((argb >> 24) & 0xFFu);
            byte r = (byte)((argb >> 16) & 0xFFu);
            byte g = (byte)((argb >> 8) & 0xFFu);
            byte b = (byte)(argb & 0xFFu);
            return new RgbaColor(r, g, b, a);
        }

        public uint ToHex() =>
            ((uint)A << 24) | ((uint)R << 16) | ((uint)G << 8) | B;

        public bool Equals(RgbaColor other) =>
            R == other.R && G == other.G && B == other.B && A == other.A;

        public override bool Equals(object? obj) =>
            obj is RgbaColor other && Equals(other);

        public override int GetHashCode() =>
            (int)ToHex();

        public static bool operator ==(RgbaColor left, RgbaColor right) => left.Equals(right);
        public static bool operator !=(RgbaColor left, RgbaColor right) => !left.Equals(right);

        public override string ToString() => $"#{ToHex():X8}";
    }

    public readonly struct SignalTrapConfig
    {
        public readonly float SignalTriggerRangeM;
        public readonly float BlindSpotMinZ;
        public readonly float BlindSpotMaxZ;
        public readonly float MinReactionDelaySec;
        public readonly float MaxReactionDelaySec;
        public readonly float ExitIntervalMinM;
        public readonly float ExitIntervalMaxM;
        public readonly float ExitZoneHalfWidthM;
        public readonly float PipDurationSec;
        public readonly float BaitSpeedDeltaMph;

        public static readonly SignalTrapConfig Default = new SignalTrapConfig(
            signalTriggerRangeM: 32f,
            blindSpotMinZ: -14f,
            blindSpotMaxZ: 20f,
            minReactionDelaySec: 0.25f,
            maxReactionDelaySec: 0.34f,
            exitIntervalMinM: 440f,
            exitIntervalMaxM: 465f,
            exitZoneHalfWidthM: 28f,
            pipDurationSec: 1.80f,
            baitSpeedDeltaMph: 16f);

        public SignalTrapConfig(
            float signalTriggerRangeM = 32f,
            float blindSpotMinZ = -14f,
            float blindSpotMaxZ = 20f,
            float minReactionDelaySec = 0.25f,
            float maxReactionDelaySec = 0.34f,
            float exitIntervalMinM = 440f,
            float exitIntervalMaxM = 465f,
            float exitZoneHalfWidthM = 28f,
            float pipDurationSec = 1.80f,
            float baitSpeedDeltaMph = 16f)
        {
            SignalTriggerRangeM = signalTriggerRangeM;
            BlindSpotMinZ = blindSpotMinZ;
            BlindSpotMaxZ = blindSpotMaxZ;
            MinReactionDelaySec = minReactionDelaySec;
            MaxReactionDelaySec = maxReactionDelaySec;
            ExitIntervalMinM = exitIntervalMinM;
            ExitIntervalMaxM = exitIntervalMaxM;
            ExitZoneHalfWidthM = exitZoneHalfWidthM;
            PipDurationSec = pipDurationSec;
            BaitSpeedDeltaMph = baitSpeedDeltaMph;
        }
    }

    public readonly struct ExitObjective
    {
        public readonly int ExitNumber;
        public readonly string ExitName;
        public readonly int ExitLaneIndex; // 0 = left exit (LHT), 1 = right exit (RHT)
        public readonly float StartZ;
        public readonly float ExitZ;
        public readonly bool IsRightSide;
        public readonly int LastAnnouncedMilestoneM;

        public ExitObjective(
            int exitNumber,
            string exitName,
            int exitLaneIndex,
            float startZ,
            float exitZ,
            bool isRightSide,
            int lastAnnouncedMilestoneM = 9999)
        {
            ExitNumber = exitNumber;
            ExitName = exitName ?? string.Empty;
            ExitLaneIndex = exitLaneIndex;
            StartZ = startZ;
            ExitZ = exitZ;
            IsRightSide = isRightSide;
            LastAnnouncedMilestoneM = lastAnnouncedMilestoneM;
        }

        public float TargetCenterX => IsRightSide ? 0.56f : -0.56f;

        public ExitObjective WithLastAnnouncedMilestone(int milestoneM) =>
            new ExitObjective(ExitNumber, ExitName, ExitLaneIndex, StartZ, ExitZ, IsRightSide, milestoneM);
    }

    public readonly struct PettyReactionPip
    {
        public readonly int AiVehicleId;
        public readonly string DriverLine;
        public readonly bool IsBaited;
        public readonly float RemainingSec;
        public readonly float MaxSec;
        public readonly RgbaColor CarColor;
        public readonly TrafficKind Kind;

        public PettyReactionPip(
            int aiVehicleId,
            string driverLine,
            bool isBaited,
            float remainingSec,
            float maxSec,
            RgbaColor carColor,
            TrafficKind kind)
        {
            AiVehicleId = aiVehicleId;
            DriverLine = driverLine ?? string.Empty;
            IsBaited = isBaited;
            RemainingSec = remainingSec;
            MaxSec = maxSec;
            CarColor = carColor;
            Kind = kind;
        }
    }

    public readonly struct ExitResultStamp
    {
        public readonly MergeQuality Quality;
        public readonly string ExitName;
        public readonly int CashDelta;
        public readonly float RemainingSec;

        public ExitResultStamp(
            MergeQuality quality,
            string exitName,
            int cashDelta,
            float remainingSec)
        {
            Quality = quality;
            ExitName = exitName ?? string.Empty;
            CashDelta = cashDelta;
            RemainingSec = remainingSec;
        }
    }

    public struct SignalTrapTelemetry
    {
        public SignalDirection ActiveSignal;
        public bool SignalBlinkOn;
        public ExitObjective? ExitObjective;
        public int ExitDistanceM;
        public int ActiveBlockerCount;
        public int BaitedCount;
        public int ExitsCleared;
        public int ExitsMissed;
        public PettyReactionPip? ReactionPip;
        public ExitResultStamp? ExitStamp;
        public string? LastSideCue;
    }

    public readonly struct TrafficCar
    {
        public readonly int Id;
        public readonly float X;
        public readonly float Z;
        public readonly float Speed; // mph (negative if oncoming)
        public readonly bool Oncoming;
        public readonly TrafficKind Kind;
        public readonly RgbaColor Color;
        public readonly bool NearMissed;
        public readonly RouteBranch Branch;
        public readonly PettyAiState AiState;
        public readonly float PettyTimer;
        public readonly float ReactionDelay;
        public readonly float TargetOffsetZ;
        public readonly SignalDirection BlinkerDir;
        public readonly bool PettyEngagedOnce;
        public readonly bool IsRival;

        public TrafficCar(
            int id,
            float x,
            float z,
            float speed,
            bool oncoming,
            TrafficKind kind,
            RgbaColor color,
            bool nearMissed = false,
            RouteBranch branch = RouteBranch.Main,
            PettyAiState aiState = PettyAiState.Cruising,
            float pettyTimer = 0f,
            float reactionDelay = 0.32f,
            float targetOffsetZ = 0f,
            SignalDirection blinkerDir = SignalDirection.None,
            bool pettyEngagedOnce = false,
            bool isRival = false)
        {
            Id = id;
            X = x;
            Z = z;
            Speed = speed;
            Oncoming = oncoming;
            Kind = kind;
            Color = color;
            NearMissed = nearMissed;
            Branch = branch;
            AiState = aiState;
            PettyTimer = pettyTimer;
            ReactionDelay = reactionDelay;
            TargetOffsetZ = targetOffsetZ;
            BlinkerDir = blinkerDir;
            PettyEngagedOnce = pettyEngagedOnce;
            IsRival = isRival;
        }

        public TrafficCar With(
            float? x = null,
            float? z = null,
            float? speed = null,
            bool? nearMissed = null,
            PettyAiState? aiState = null,
            float? pettyTimer = null,
            float? reactionDelay = null,
            float? targetOffsetZ = null,
            SignalDirection? blinkerDir = null,
            bool? pettyEngagedOnce = null,
            bool? isRival = null) =>
            new TrafficCar(
                Id,
                x ?? X,
                z ?? Z,
                speed ?? Speed,
                Oncoming,
                Kind,
                Color,
                nearMissed ?? NearMissed,
                Branch,
                aiState ?? AiState,
                pettyTimer ?? PettyTimer,
                reactionDelay ?? ReactionDelay,
                targetOffsetZ ?? TargetOffsetZ,
                blinkerDir ?? BlinkerDir,
                pettyEngagedOnce ?? PettyEngagedOnce,
                isRival ?? IsRival);
    }

    public readonly struct PoliceUnit
    {
        public readonly int Id;
        public readonly float X;
        public readonly float Z;
        public readonly float Speed;
        public readonly float Vx;
        public readonly float Hp;
        public readonly float MaxHp;
        public readonly PolicePursuitState State;
        public readonly float WreckTimer;
        public readonly float SpinAngle;
        public readonly int BoxSide;
        public readonly float FlankTimer;

        public PoliceUnit(
            int id,
            float x,
            float z,
            float speed,
            float vx = 0f,
            float hp = 100f,
            float maxHp = 100f,
            PolicePursuitState state = PolicePursuitState.Intercept,
            float wreckTimer = 0f,
            float spinAngle = 0f,
            int boxSide = 1,
            float flankTimer = 0f)
        {
            Id = id;
            X = x;
            Z = z;
            Speed = speed;
            Vx = vx;
            Hp = hp;
            MaxHp = maxHp;
            State = state;
            WreckTimer = wreckTimer;
            SpinAngle = spinAngle;
            BoxSide = boxSide;
            FlankTimer = flankTimer;
        }

        public PoliceUnit With(
            float? x = null,
            float? z = null,
            float? speed = null,
            float? vx = null,
            float? hp = null,
            PolicePursuitState? state = null,
            float? wreckTimer = null,
            float? spinAngle = null,
            float? flankTimer = null) =>
            new PoliceUnit(
                Id,
                x ?? X,
                z ?? Z,
                speed ?? Speed,
                vx ?? Vx,
                hp ?? Hp,
                MaxHp,
                state ?? State,
                wreckTimer ?? WreckTimer,
                spinAngle ?? SpinAngle,
                BoxSide,
                flankTimer ?? FlankTimer);
    }

    public readonly struct NitroPickup
    {
        public readonly int Id;
        public readonly float X;
        public readonly float Z;
        public readonly RouteBranch Branch;
        public readonly float FuelValue;
        public readonly bool Collected;
        public readonly PickupKind Kind;
        public readonly float HealFraction;

        public NitroPickup(
            int id,
            float x,
            float z,
            RouteBranch branch = RouteBranch.Main,
            float fuelValue = HighwayConstants.NitroPickupRefill,
            bool collected = false,
            PickupKind kind = PickupKind.Nitro,
            float healFraction = HighwayConstants.HealthPickupFraction)
        {
            Id = id;
            X = x;
            Z = z;
            Branch = branch;
            FuelValue = fuelValue;
            Collected = collected;
            Kind = kind;
            HealFraction = healFraction;
        }

        public NitroPickup WithCollected(bool collected) =>
            new NitroPickup(Id, X, Z, Branch, FuelValue, collected, Kind, HealFraction);
    }

    public readonly struct RoadHazard
    {
        public readonly int Id;
        public readonly RoadHazardKind Kind;
        public readonly float X;
        public readonly float Z;
        public readonly float Vx;
        public readonly float SignalPhase;
        public readonly bool Triggered;
        public readonly RouteBranch Branch;

        public RoadHazard(
            int id,
            RoadHazardKind kind,
            float x,
            float z,
            float vx = 0f,
            float signalPhase = 0f,
            bool triggered = false,
            RouteBranch branch = RouteBranch.Main)
        {
            Id = id;
            Kind = kind;
            X = x;
            Z = z;
            Vx = vx;
            SignalPhase = signalPhase;
            Triggered = triggered;
            Branch = branch;
        }

        public RoadHazard With(float? x = null, float? signalPhase = null, bool? triggered = null) =>
            new RoadHazard(Id, Kind, x ?? X, Z, Vx, signalPhase ?? SignalPhase, triggered ?? Triggered, Branch);
    }
}
