using System;

namespace SignalTrap.Core
{
    /// <summary>
    /// Unity JsonUtility and System.Text.Json (IncludeFields = true) compatible catalog DTOs.
    /// Plain public fields avoid reflection/property mismatch across both serializers.
    /// </summary>
    [Serializable]
    public sealed class VehicleDefDto
    {
        public int id;
        public string name = string.Empty;
        public string subtitle = string.Empty;
        public int price;
        public uint primaryColorHex;
        public uint accentColorHex;
        public float baseTopSpeed;
        public float baseAccel;
        public float baseHandling;
        public int baseArmor;
        public float baseNitro;
        public string vehicleClass = string.Empty;
        public string carKind = string.Empty;
        public float massKg = 1480f;
        public float widthScale = 1.0f;
        public float heightScale = 1.0f;
        public float maxLeanMult = 1.0f;
        public float offRoadMult = 1.0f;
        public float jumpMult = 1.0f;
        public float gravityMult = 1.0f;
        public float ramPower = 1.0f;
        public float brakeMult = 1.0f;
        public float baseGrip = 1.0f;
        public bool hasWing;
        public bool isPoliceLivery;
        public bool isTaxiLivery;
        public string engineConfig = string.Empty;
        public int displacementCc;
        public int cylinders;
        public int idleRpm = 1350;
        public int redlineRpm = 10500;
        public bool isCvt;
        public string exhaustTag = string.Empty;
        public string powerBadge = string.Empty;
    }

    [Serializable]
    public sealed class VehicleCatalogDto
    {
        public int schemaVersion = 1;
        public VehicleDefDto[] vehicles = Array.Empty<VehicleDefDto>();
    }

    [Serializable]
    public sealed class TrackDefDto
    {
        public int index;
        public string name = string.Empty;
        public string subtitle = string.Empty;
        public float lengthMeters;
        public int rivalCount;
        public int rewardFirst;
        public float trafficDensity;
        public float copAggressive;
        public string biomeId = string.Empty;
        public uint accentHex;
        public string country = "USA";
        public string regionLabel = string.Empty;
        public string surfaceLabel = "ASPHALT";
        public float mapX = 0.25f;
        public float mapY = 0.36f;
        public float pinOffsetX;
        public float pinOffsetY;
        public float roadRageLevel = 0.65f;
        public float gripMult = 1.0f;
        public float dirtAmount;
        public string[] traits = Array.Empty<string>();
        public string worldRegion = "USA";
        public int difficultyTier = 1;
        public bool isLeftHandTraffic;
        public bool usesMph = true;
        public bool usesWhiteCenterline;
    }

    [Serializable]
    public sealed class TrackCatalogDto
    {
        public int schemaVersion = 1;
        public TrackDefDto[] tracks = Array.Empty<TrackDefDto>();
    }

    [Serializable]
    public sealed class BiomeDefDto
    {
        public string id = string.Empty;
        public uint skyTopHex;
        public uint skyMidHex;
        public uint skyHorizonHex;
        public uint sunColorHex;
        public uint mountainFarHex;
        public uint mountainNearHex;
        public uint groundAHex;
        public uint groundBHex;
        public uint roadAHex;
        public uint roadBHex;
        public uint rumbleAHex;
        public uint rumbleBHex;
        public uint stripeColorHex;
        public uint fogTintHex;
        public bool hasOceanLeft;
        public bool isNight;
        public bool wetAsphalt;
        public string weather = "Clear";
    }

    [Serializable]
    public sealed class BiomeCatalogDto
    {
        public int schemaVersion = 1;
        public BiomeDefDto[] biomes = Array.Empty<BiomeDefDto>();
    }

    [Serializable]
    public sealed class OperatorDefDto
    {
        public int id;
        public string callsign = string.Empty;
        public string codename = string.Empty;
        public string perkSummary = string.Empty;
        public int price;
        public uint suitColorHex;
        public uint accentColorHex;
        public int armorBonus;
        public float meleeMult = 1.0f;
        public float speedBonusMph;
        public float evasionMult = 1.0f;
        public float cashMult = 1.0f;
    }

    [Serializable]
    public sealed class OperatorCatalogDto
    {
        public int schemaVersion = 1;
        public OperatorDefDto[] operators = Array.Empty<OperatorDefDto>();
    }

    [Serializable]
    public sealed class PaintDefDto
    {
        public string id = string.Empty;
        public string name = string.Empty;
        public ulong colorHex;
        public string finishType = "STOCK";
        public int priceCash;
        public int priceTokens;
        public int unlockPassTier;
        public bool isVipExclusive;
        public string subtitle = string.Empty;
    }

    [Serializable]
    public sealed class UnderglowDefDto
    {
        public string id = string.Empty;
        public string name = string.Empty;
        public ulong colorHex;
        public float intensity = 1.0f;
        public int priceCash;
        public int priceTokens;
        public bool isVipExclusive;
    }

    [Serializable]
    public sealed class NitroFlameDefDto
    {
        public string id = string.Empty;
        public string name = string.Empty;
        public ulong coreColorHex;
        public ulong outerColorHex;
        public int priceCash;
        public int priceTokens;
    }

    [Serializable]
    public sealed class StoreProductDto
    {
        public string id = string.Empty;
        public string skuId = string.Empty;
        public string kind = string.Empty;
        public string title = string.Empty;
        public string badge = string.Empty;
        public string priceDisplay = string.Empty;
        public string description = string.Empty;
        public int tokensGrant;
        public int cashGrant;
        public bool grantsVip;
        public bool grantsRoadPassVip;
        public string bonusPaintId = string.Empty;
        public string bonusUnderglowId = string.Empty;
        public bool isOneTime;
        public bool isBestValue;
    }

    [Serializable]
    public sealed class RoadPassTierDto
    {
        public int tier;
        public int xpRequired;
        public string freeKind = string.Empty;
        public int freeAmount;
        public string freeItemId = string.Empty;
        public string freeLabel = string.Empty;
        public string vipKind = string.Empty;
        public int vipAmount;
        public string vipItemId = string.Empty;
        public string vipLabel = string.Empty;
    }

    [Serializable]
    public sealed class MonetizationCatalogDto
    {
        public int schemaVersion = 1;
        public PaintDefDto[] paints = Array.Empty<PaintDefDto>();
        public UnderglowDefDto[] underglows = Array.Empty<UnderglowDefDto>();
        public NitroFlameDefDto[] nitroFlames = Array.Empty<NitroFlameDefDto>();
        public StoreProductDto[] storeProducts = Array.Empty<StoreProductDto>();
        public RoadPassTierDto[] roadPassTiers = Array.Empty<RoadPassTierDto>();
    }

    [Serializable]
    public sealed class AudioBankDefDto
    {
        public string id = string.Empty;
        public string category = string.Empty;
        public string clipPath = string.Empty;
        public float baseVolume = 1.0f;
        public float basePitch = 1.0f;
        public bool loop;
        public string engineConfig = string.Empty;
        public int minRpm;
        public int maxRpm;
    }

    [Serializable]
    public sealed class AudioBankCatalogDto
    {
        public int schemaVersion = 1;
        public AudioBankDefDto[] banks = Array.Empty<AudioBankDefDto>();
    }
}
