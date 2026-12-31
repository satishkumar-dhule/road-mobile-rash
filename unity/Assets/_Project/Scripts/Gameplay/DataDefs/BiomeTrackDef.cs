using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Gameplay.DataDefs
{
    /// <summary>
    /// Typed ScriptableObject for hero photoreal biomes (biomes_hero.json) and lighting/PAD metadata.
    /// </summary>
    [CreateAssetMenu(fileName = "BiomeDef", menuName = "SignalTrap/Data/Biome Def")]
    public sealed class BiomeDef : ScriptableObject
    {
        public string id = string.Empty;
        public string displayName = string.Empty;
        [TextArea] public string description = string.Empty;
        public RashWeather weatherType = RashWeather.Clear;
        public Color skyTopColor = Color.black;
        public Color skyMidColor = Color.gray;
        public Color skyHorizonColor = Color.gray;
        public Color sunColor = Color.white;
        public Color fogColor = Color.gray;
        public Color roadBaseColor = Color.gray;
        public Color stripeColor = Color.white;
        public Color lampColor = Color.yellow;
        public float sunElevationDeg = 20f;
        public float sunAzimuthDeg = 140f;
        public float sunIntensity = 1.0f;
        public float ambientIntensity = 0.6f;
        public float reflectionIntensity = 0.8f;
        public float fogDensity = 0.008f;
        [Range(0f, 1f)] public float wetness;
        [Range(0f, 1f)] public float puddleStrength;
        public float exposureBias;
        public bool isNight;
        public bool isLeftHandTraffic;
        public string addressableGroup = "Biome_Base";
        public string padDeliveryMode = "install-time";

        public BiomeDefDto ToDto()
        {
            return new BiomeDefDto
            {
                id = id,
                skyTopHex = PackRgb(skyTopColor),
                skyMidHex = PackRgb(skyMidColor),
                skyHorizonHex = PackRgb(skyHorizonColor),
                sunColorHex = PackRgb(sunColor),
                roadAHex = PackRgb(roadBaseColor),
                roadBHex = PackRgb(roadBaseColor),
                stripeColorHex = PackRgb(stripeColor),
                fogTintHex = PackRgb(fogColor),
                isNight = isNight,
                wetAsphalt = wetness > 0.25f,
                weather = weatherType.ToString()
            };
        }

        private static uint PackRgb(Color32 c)
        {
            return ((uint)c.r << 16) | ((uint)c.g << 8) | c.b;
        }
    }

    /// <summary>
    /// Typed ScriptableObject mirroring tracks.json route definitions.
    /// </summary>
    [CreateAssetMenu(fileName = "BiomeTrackDef", menuName = "SignalTrap/Data/Track Def")]
    public sealed class BiomeTrackDef : ScriptableObject
    {
        public int index;
        public string trackName = string.Empty;
        public string subtitle = string.Empty;
        public float lengthMeters = HighwayConstants.LapLengthM * HighwayConstants.DefaultTotalLaps;
        public int rivalCount = 5;
        public int rewardFirst = 1000;
        public float trafficDensity = 0.7f;
        public float copAggressive = 0.5f;
        public string heroBiomeId = string.Empty;
        public Color accentColor = new Color(1f, 0.72f, 0.01f, 1f);
        public string country = "USA";
        public string regionLabel = string.Empty;
        public string worldRegion = "USA";
        public string surfaceLabel = "ASPHALT";
        public float mapX = 0.25f;
        public float mapY = 0.36f;
        public float roadRageLevel = 0.65f;
        public float gripMult = 1.0f;
        public float dirtAmount;
        public int difficultyTier = 1;
        public bool isLeftHandTraffic;
        public bool usesMph = true;
        public bool usesWhiteCenterline;
        public bool isUrban;
        public bool isDesert;
        public bool isTropical;
        public RashWeather weather = RashWeather.Clear;
        public bool isNight;
        public bool wetAsphalt;
        public bool hasOceanLeft;

        public TrackDefDto ToDto()
        {
            Color32 c = accentColor;
            return new TrackDefDto
            {
                index = index,
                name = trackName,
                subtitle = subtitle,
                lengthMeters = lengthMeters,
                rivalCount = rivalCount,
                rewardFirst = rewardFirst,
                trafficDensity = trafficDensity,
                copAggressive = copAggressive,
                biomeId = heroBiomeId,
                accentHex = ((uint)c.r << 16) | ((uint)c.g << 8) | c.b,
                country = country,
                regionLabel = regionLabel,
                worldRegion = worldRegion,
                surfaceLabel = surfaceLabel,
                mapX = mapX,
                mapY = mapY,
                roadRageLevel = roadRageLevel,
                gripMult = gripMult,
                dirtAmount = dirtAmount,
                difficultyTier = difficultyTier,
                isLeftHandTraffic = isLeftHandTraffic,
                usesMph = usesMph,
                usesWhiteCenterline = usesWhiteCenterline
            };
        }
    }
}
