using System;
using System.Globalization;
using System.IO;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using UnityEditor;
using UnityEngine;

namespace SignalTrap.Editor
{
    /// <summary>
    /// Imports raw JSON catalogs from <c>Assets/_Project/Data/*.json</c> into typed
    /// ScriptableObject assets under <c>Assets/_Project/ScriptableObjects/</c>.
    /// Preserves existing asset GUIDs when re-importing.
    /// </summary>
    public static class CatalogJsonImporter
    {
        private const string OutputRoot = "Assets/_Project/ScriptableObjects";

        [MenuItem("SignalTrap/Import JSON Catalogs", priority = 100)]
        public static void ImportAll()
        {
            EnsureFolder(OutputRoot);
            EnsureFolder($"{OutputRoot}/Vehicles");
            EnsureFolder($"{OutputRoot}/Tracks");
            EnsureFolder($"{OutputRoot}/Biomes");
            EnsureFolder($"{OutputRoot}/Operators");
            EnsureFolder($"{OutputRoot}/Audio");
            EnsureFolder($"{OutputRoot}/Economy");

            int vehiclesCount = ImportVehicles();
            int tracksCount = ImportTracks();
            int biomesCount = ImportBiomes();
            int operatorsCount = ImportOperators();
            int audioCount = ImportAudioBanks();
            int economyCount = ImportMonetization();

            AssetDatabase.SaveAssets();
            AssetDatabase.Refresh();

            Debug.Log(
                $"[CatalogJsonImporter] Import complete: " +
                $"{vehiclesCount} vehicles, {tracksCount} tracks, {biomesCount} biomes, " +
                $"{operatorsCount} operators, {audioCount} audio bank catalog, {economyCount} economy catalog.");
        }

        private static int ImportVehicles()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "vehicles.json");
            if (!TryReadJson(path, out VehicleItemsJson root) || root?.items == null)
            {
                return 0;
            }

            int count = 0;
            foreach (VehicleJson item in root.items)
            {
                if (item == null) continue;
                string safeName = SanitizeFileName(item.name);
                string assetPath = $"{OutputRoot}/Vehicles/Vehicle_{item.id:D2}_{safeName}.asset";

                VehicleDef def = LoadOrCreateAsset<VehicleDef>(assetPath);
                def.id = item.id;
                def.displayName = item.name ?? string.Empty;
                def.subtitle = item.subtitle ?? string.Empty;
                def.price = item.price;
                def.primaryColor = ParseHexColor(item.primaryColorHex, Color.white);
                def.accentColor = ParseHexColor(item.accentColorHex, Color.white);
                def.baseTopSpeed = item.baseTopSpeed;
                def.baseAccel = item.baseAccel;
                def.baseHandling = item.baseHandling;
                def.baseArmor = item.baseArmor;
                def.baseNitro = item.baseNitro;
                def.vehicleClass = item.vehicleClass ?? "STREET";
                def.carKind = item.carKind ?? "SEDAN";
                def.massKg = item.massKg;
                def.widthScale = item.widthScale;
                def.heightScale = item.heightScale;
                def.maxLeanMult = item.maxLeanMult;
                def.offRoadMult = item.offRoadMult;
                def.jumpMult = item.jumpMult;
                def.gravityMult = item.gravityMult;
                def.ramPower = item.ramPower;
                def.brakeMult = item.brakeMult;
                def.baseGrip = item.baseGrip;
                def.hasWing = item.hasWing;
                def.isPoliceLivery = item.isPoliceLivery;
                def.isTaxiLivery = item.isTaxiLivery;
                def.engineConfig = item.engineConfig ?? string.Empty;
                def.displacementCc = item.displacementCc;
                def.cylinders = item.cylinders;
                def.idleRpm = item.idleRpm;
                def.redlineRpm = item.redlineRpm;
                def.isCvt = item.isCvt;
                def.exhaustTag = item.exhaustTag ?? string.Empty;
                def.powerBadge = item.powerBadge ?? string.Empty;
                def.assetPrefabKey = item.assetPrefabKey ?? string.Empty;

                EditorUtility.SetDirty(def);
                count++;
            }

            return count;
        }

        private static int ImportTracks()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "tracks.json");
            if (!TryReadJson(path, out TrackItemsJson root) || root?.items == null)
            {
                return 0;
            }

            int count = 0;
            foreach (TrackJson item in root.items)
            {
                if (item == null) continue;
                string safeName = SanitizeFileName(item.name);
                string assetPath = $"{OutputRoot}/Tracks/Track_{item.index:D2}_{safeName}.asset";

                BiomeTrackDef def = LoadOrCreateAsset<BiomeTrackDef>(assetPath);
                def.index = item.index;
                def.trackName = item.name ?? string.Empty;
                def.subtitle = item.subtitle ?? string.Empty;
                def.lengthMeters = item.lengthMeters;
                def.rivalCount = item.rivalCount;
                def.rewardFirst = item.rewardFirst;
                def.trafficDensity = item.trafficDensity;
                def.copAggressive = item.copAggressive;
                def.heroBiomeId = item.heroBiomeId ?? string.Empty;
                def.accentColor = ParseHexColor(item.accentHex, new Color(1f, 0.72f, 0.01f, 1f));
                def.country = item.country ?? "USA";
                def.regionLabel = item.regionLabel ?? string.Empty;
                def.worldRegion = item.worldRegion ?? "USA";
                def.surfaceLabel = item.surfaceLabel ?? "ASPHALT";
                def.mapX = item.mapX;
                def.mapY = item.mapY;
                def.roadRageLevel = item.roadRageLevel;
                def.gripMult = item.gripMult;
                def.dirtAmount = item.dirtAmount;
                def.difficultyTier = item.difficultyTier;
                def.isLeftHandTraffic = item.isLeftHandTraffic;
                def.usesMph = item.usesMph;
                def.usesWhiteCenterline = item.usesWhiteCenterline;
                def.isUrban = item.isUrban;
                def.isDesert = item.isDesert;
                def.isTropical = item.isTropical;
                def.weather = ParseWeather(item.weather);
                def.isNight = item.isNight;
                def.wetAsphalt = item.wetAsphalt;
                def.hasOceanLeft = item.hasOceanLeft;

                EditorUtility.SetDirty(def);
                count++;
            }

            return count;
        }

        private static int ImportBiomes()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "biomes_hero.json");
            if (!TryReadJson(path, out BiomeItemsJson root) || root?.items == null)
            {
                return 0;
            }

            int count = 0;
            foreach (BiomeJson item in root.items)
            {
                if (item == null) continue;
                string safeId = SanitizeFileName(item.id);
                string assetPath = $"{OutputRoot}/Biomes/Biome_{safeId}.asset";

                BiomeDef def = LoadOrCreateAsset<BiomeDef>(assetPath);
                def.id = item.id ?? string.Empty;
                def.displayName = item.displayName ?? string.Empty;
                def.description = item.description ?? string.Empty;
                def.weatherType = ParseWeather(item.weatherType);
                def.skyTopColor = ParseHexColor(item.skyTopHex, Color.black);
                def.skyMidColor = ParseHexColor(item.skyMidHex, Color.gray);
                def.skyHorizonColor = ParseHexColor(item.skyHorizonHex, Color.gray);
                def.sunColor = ParseHexColor(item.sunColorHex, Color.white);
                def.fogColor = ParseHexColor(item.fogColorHex, Color.gray);
                def.roadBaseColor = ParseHexColor(item.roadBaseHex, Color.gray);
                def.stripeColor = ParseHexColor(item.stripeColorHex, Color.white);
                def.lampColor = ParseHexColor(item.lampColorHex, Color.yellow);
                def.sunElevationDeg = item.sunElevationDeg;
                def.sunAzimuthDeg = item.sunAzimuthDeg;
                def.sunIntensity = item.sunIntensity;
                def.ambientIntensity = item.ambientIntensity;
                def.reflectionIntensity = item.reflectionIntensity;
                def.fogDensity = item.fogDensity;
                def.wetness = item.wetness;
                def.puddleStrength = item.puddleStrength;
                def.exposureBias = item.exposureBias;
                def.isNight = item.isNight;
                def.isLeftHandTraffic = item.isLeftHandTraffic;
                def.addressableGroup = item.addressableGroup ?? "Biome_Base";
                def.padDeliveryMode = item.padDeliveryMode ?? "install-time";

                EditorUtility.SetDirty(def);
                count++;
            }

            return count;
        }

        private static int ImportOperators()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "operators.json");
            if (!TryReadJson(path, out OperatorItemsJson root) || root?.items == null)
            {
                return 0;
            }

            int count = 0;
            foreach (OperatorJson item in root.items)
            {
                if (item == null) continue;
                string safeName = SanitizeFileName(item.callsign);
                string assetPath = $"{OutputRoot}/Operators/Operator_{item.id:D2}_{safeName}.asset";

                OperatorDef def = LoadOrCreateAsset<OperatorDef>(assetPath);
                def.id = item.id;
                def.callsign = item.callsign ?? string.Empty;
                def.codename = item.codename ?? string.Empty;
                def.perkSummary = item.perkSummary ?? string.Empty;
                def.price = item.price;
                def.suitColor = ParseHexColor(item.suitColorHex, Color.gray);
                def.accentColor = ParseHexColor(item.accentColorHex, Color.yellow);
                def.armorBonus = item.armorBonus;
                def.speedBonusMph = item.speedBonusMph;
                def.evasionMult = item.evasionMult;
                def.cashMult = item.cashMult;
                def.impactMult = item.impactMult;

                EditorUtility.SetDirty(def);
                count++;
            }

            return count;
        }

        private static int ImportAudioBanks()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "audio_banks.json");
            if (!TryReadJson(path, out AudioBanksJson json) || json == null)
            {
                return 0;
            }

            string assetPath = $"{OutputRoot}/Audio/AudioBankCatalog.asset";
            AudioBankDef def = LoadOrCreateAsset<AudioBankDef>(assetPath);

            def.masterBanks = json.masterBanks ?? Array.Empty<string>();
            def.vehicles = json.vehicles ?? Array.Empty<AudioBankDef.VehicleAudioEntry>();
            def.environments = json.environments ?? Array.Empty<AudioBankDef.EnvironmentAudioEntry>();
            def.signalTrapEvents = json.signalTrap ?? Array.Empty<AudioBankDef.NamedEventEntry>();
            def.pursuitEvents = json.pursuit ?? Array.Empty<AudioBankDef.NamedEventEntry>();
            def.uiEvents = json.ui ?? Array.Empty<AudioBankDef.NamedEventEntry>();

            EditorUtility.SetDirty(def);
            return 1;
        }

        private static int ImportMonetization()
        {
            string path = Path.Combine(Application.dataPath, "_Project", "Data", "monetization.json");
            if (!TryReadJson(path, out MonetizationJson json) || json == null)
            {
                return 0;
            }

            string assetPath = $"{OutputRoot}/Economy/EconomyCatalog.asset";
            EconomyCatalogDef def = LoadOrCreateAsset<EconomyCatalogDef>(assetPath);

            def.seasonTitle = json.seasonTitle ?? "SEASON 1 // SIGNAL FURY";
            def.repairContinueTokens = json.repairContinueTokens;
            def.totalTracksMaxStars = json.totalTracksMaxStars;

            def.paints = MapArray(json.paints, p => new PaintDefDto
            {
                id = p.id ?? string.Empty,
                name = p.name ?? string.Empty,
                colorHex = ParseHexToArgbUlong(p.colorHex, 0xFFFFFFFFUL),
                finishType = p.finishType ?? "STOCK",
                priceCash = p.priceCash,
                priceTokens = p.priceTokens,
                unlockPassTier = p.unlockPassTier,
                isVipExclusive = p.isVipExclusive,
                subtitle = p.subtitle ?? string.Empty
            });

            def.underglows = MapArray(json.underglows, u => new UnderglowDefDto
            {
                id = u.id ?? string.Empty,
                name = u.name ?? string.Empty,
                colorHex = ParseHexToArgbUlong(u.colorHex, 0xFFFFFFFFUL),
                intensity = u.intensity,
                priceCash = u.priceCash,
                priceTokens = u.priceTokens,
                isVipExclusive = u.isVipExclusive
            });

            def.nitroFlames = MapArray(json.nitroFlames, n => new NitroFlameDefDto
            {
                id = n.id ?? string.Empty,
                name = n.name ?? string.Empty,
                coreColorHex = ParseHexToArgbUlong(n.coreColorHex, 0xFFFFFFFFUL),
                outerColorHex = ParseHexToArgbUlong(n.outerColorHex, 0xFFFFFFFFUL),
                priceCash = n.priceCash,
                priceTokens = n.priceTokens
            });

            def.leagues = MapArray(json.leagues, l => new EconomyCatalogDef.LeagueEntry
            {
                id = l.id ?? string.Empty,
                title = l.title ?? string.Empty,
                minRating = l.minRating,
                accentColor = ParseHexColor(l.accentHex, Color.white),
                weeklyTokenBonus = l.weeklyTokenBonus
            });

            def.contracts = json.contracts ?? Array.Empty<EconomyCatalogDef.ContractEntry>();
            def.roadPassTiers = json.roadPassTiers ?? Array.Empty<RoadPassTierDto>();
            def.dailyCalendar = json.dailyCalendar ?? Array.Empty<EconomyCatalogDef.DailyRewardEntry>();
            def.storeProducts = json.storeProducts ?? Array.Empty<StoreProductDto>();

            EditorUtility.SetDirty(def);
            return 1;
        }

        private static bool TryReadJson<T>(string assetRelativePath, out T result) where T : class
        {
            result = null;
            if (!File.Exists(assetRelativePath))
            {
                Debug.LogWarning($"[CatalogJsonImporter] Missing JSON file: {assetRelativePath}");
                return false;
            }

            try
            {
                string raw = File.ReadAllText(assetRelativePath);
                result = JsonUtility.FromJson<T>(raw);
                if (result == null)
                {
                    Debug.LogError($"[CatalogJsonImporter] Failed to deserialize {assetRelativePath} as {typeof(T).Name}.");
                    return false;
                }
                return true;
            }
            catch (Exception ex)
            {
                Debug.LogError($"[CatalogJsonImporter] Error reading {assetRelativePath}: {ex.Message}");
                return false;
            }
        }

        private static T LoadOrCreateAsset<T>(string assetPath) where T : ScriptableObject
        {
            T existing = AssetDatabase.LoadAssetAtPath<T>(assetPath);
            if (existing != null)
            {
                return existing;
            }

            T created = ScriptableObject.CreateInstance<T>();
            AssetDatabase.CreateAsset(created, assetPath);
            return created;
        }

        private static void EnsureFolder(string assetFolderPath)
        {
            if (AssetDatabase.IsValidFolder(assetFolderPath))
            {
                return;
            }

            string normalized = assetFolderPath.Replace('\\', '/').TrimEnd('/');
            int slash = normalized.LastIndexOf('/');
            if (slash <= 0)
            {
                return;
            }

            string parent = normalized.Substring(0, slash);
            string child = normalized.Substring(slash + 1);
            EnsureFolder(parent);
            if (!AssetDatabase.IsValidFolder(normalized))
            {
                AssetDatabase.CreateFolder(parent, child);
            }
        }

        private static string SanitizeFileName(string raw)
        {
            if (string.IsNullOrWhiteSpace(raw))
            {
                return "Unnamed";
            }

            char[] buffer = raw.Trim().ToCharArray();
            for (int i = 0; i < buffer.Length; i++)
            {
                char c = buffer[i];
                if (!char.IsLetterOrDigit(c) && c != '_' && c != '-')
                {
                    buffer[i] = '_';
                }
            }

            string cleaned = new string(buffer);
            while (cleaned.Contains("__"))
            {
                cleaned = cleaned.Replace("__", "_");
            }

            return cleaned.Trim('_');
        }

        public static Color ParseHexColor(string hex, Color fallback)
        {
            if (string.IsNullOrWhiteSpace(hex))
            {
                return fallback;
            }

            string normalized = hex.Trim();
            if (normalized.StartsWith("0x", StringComparison.OrdinalIgnoreCase))
            {
                normalized = "#" + normalized.Substring(2);
            }
            else if (!normalized.StartsWith("#", StringComparison.Ordinal))
            {
                normalized = "#" + normalized;
            }

            if (ColorUtility.TryParseHtmlString(normalized, out Color parsed))
            {
                return parsed;
            }

            return fallback;
        }

        public static ulong ParseHexToArgbUlong(string hex, ulong fallback)
        {
            if (string.IsNullOrWhiteSpace(hex))
            {
                return fallback;
            }

            string raw = hex.Trim();
            if (raw.StartsWith("#", StringComparison.Ordinal))
            {
                raw = raw.Substring(1);
            }
            else if (raw.StartsWith("0x", StringComparison.OrdinalIgnoreCase))
            {
                raw = raw.Substring(2);
            }

            if (raw.Length == 6 && uint.TryParse(raw, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out uint rgb))
            {
                return 0xFF000000UL | rgb;
            }

            if (raw.Length == 8 && uint.TryParse(raw, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out uint rgba))
            {
                // #RRGGBBAA -> 0xAARRGGBB
                uint r = (rgba >> 24) & 0xFFu;
                uint g = (rgba >> 16) & 0xFFu;
                uint b = (rgba >> 8) & 0xFFu;
                uint a = rgba & 0xFFu;
                return ((ulong)a << 24) | ((ulong)r << 16) | ((ulong)g << 8) | b;
            }

            if (ColorUtility.TryParseHtmlString("#" + raw, out Color color))
            {
                Color32 c = color;
                return ((ulong)c.a << 24) | ((ulong)c.r << 16) | ((ulong)c.g << 8) | c.b;
            }

            return fallback;
        }

        private static RashWeather ParseWeather(string raw)
        {
            if (string.IsNullOrWhiteSpace(raw))
            {
                return RashWeather.Clear;
            }

            return raw.Trim().ToUpperInvariant() switch
            {
                "RAIN" => RashWeather.Rain,
                "SNOW" => RashWeather.Snow,
                "DUST" => RashWeather.Dust,
                _ => RashWeather.Clear
            };
        }

        private static TOut[] MapArray<TIn, TOut>(TIn[] source, Func<TIn, TOut> mapper)
        {
            if (source == null || source.Length == 0)
            {
                return Array.Empty<TOut>();
            }

            TOut[] result = new TOut[source.Length];
            for (int i = 0; i < source.Length; i++)
            {
                result[i] = mapper(source[i]);
            }
            return result;
        }

        [Serializable]
        private sealed class VehicleItemsJson
        {
            public VehicleJson[] items = Array.Empty<VehicleJson>();
        }

        [Serializable]
        private sealed class VehicleJson
        {
            public int id;
            public string name;
            public string subtitle;
            public int price;
            public string primaryColorHex;
            public string accentColorHex;
            public float baseTopSpeed;
            public float baseAccel;
            public float baseHandling;
            public int baseArmor;
            public float baseNitro;
            public string vehicleClass;
            public string carKind;
            public float massKg = 1480f;
            public float widthScale = 1f;
            public float heightScale = 1f;
            public float maxLeanMult = 1f;
            public float offRoadMult = 1f;
            public float jumpMult = 1f;
            public float gravityMult = 1f;
            public float ramPower = 1f;
            public float brakeMult = 1f;
            public float baseGrip = 1f;
            public bool hasWing;
            public bool isPoliceLivery;
            public bool isTaxiLivery;
            public string engineConfig;
            public int displacementCc;
            public int cylinders = 4;
            public int idleRpm = 1350;
            public int redlineRpm = 8000;
            public bool isCvt;
            public string exhaustTag;
            public string powerBadge;
            public string assetPrefabKey;
        }

        [Serializable]
        private sealed class TrackItemsJson
        {
            public TrackJson[] items = Array.Empty<TrackJson>();
        }

        [Serializable]
        private sealed class TrackJson
        {
            public int index;
            public string name;
            public string subtitle;
            public float lengthMeters;
            public int rivalCount;
            public int rewardFirst;
            public float trafficDensity;
            public float copAggressive;
            public string accentHex;
            public string country;
            public string regionLabel;
            public string worldRegion;
            public string surfaceLabel;
            public float mapX;
            public float mapY;
            public float roadRageLevel;
            public float gripMult = 1f;
            public float dirtAmount;
            public int difficultyTier = 1;
            public bool isLeftHandTraffic;
            public bool usesMph = true;
            public bool usesWhiteCenterline;
            public bool isUrban;
            public bool isDesert;
            public bool isTropical;
            public string weather;
            public bool isNight;
            public bool wetAsphalt;
            public bool hasOceanLeft;
            public string heroBiomeId;
        }

        [Serializable]
        private sealed class BiomeItemsJson
        {
            public BiomeJson[] items = Array.Empty<BiomeJson>();
        }

        [Serializable]
        private sealed class BiomeJson
        {
            public string id;
            public string displayName;
            public string description;
            public string weatherType;
            public string skyTopHex;
            public string skyMidHex;
            public string skyHorizonHex;
            public string sunColorHex;
            public string fogColorHex;
            public string roadBaseHex;
            public string stripeColorHex;
            public float sunElevationDeg;
            public float sunAzimuthDeg;
            public float sunIntensity;
            public float ambientIntensity;
            public float reflectionIntensity;
            public float fogDensity;
            public float wetness;
            public float puddleStrength;
            public string lampColorHex;
            public float exposureBias;
            public bool isNight;
            public bool isLeftHandTraffic;
            public string addressableGroup;
            public string padDeliveryMode;
        }

        [Serializable]
        private sealed class OperatorItemsJson
        {
            public OperatorJson[] items = Array.Empty<OperatorJson>();
        }

        [Serializable]
        private sealed class OperatorJson
        {
            public int id;
            public string callsign;
            public string codename;
            public string perkSummary;
            public int price;
            public string suitColorHex;
            public string accentColorHex;
            public int armorBonus;
            public float speedBonusMph;
            public float evasionMult = 1f;
            public float cashMult = 1f;
            public float impactMult = 1f;
        }

        [Serializable]
        private sealed class AudioBanksJson
        {
            public string[] masterBanks = Array.Empty<string>();
            public AudioBankDef.VehicleAudioEntry[] vehicles = Array.Empty<AudioBankDef.VehicleAudioEntry>();
            public AudioBankDef.EnvironmentAudioEntry[] environments = Array.Empty<AudioBankDef.EnvironmentAudioEntry>();
            public AudioBankDef.NamedEventEntry[] signalTrap = Array.Empty<AudioBankDef.NamedEventEntry>();
            public AudioBankDef.NamedEventEntry[] pursuit = Array.Empty<AudioBankDef.NamedEventEntry>();
            public AudioBankDef.NamedEventEntry[] ui = Array.Empty<AudioBankDef.NamedEventEntry>();
        }

        [Serializable]
        private sealed class MonetizationJson
        {
            public string seasonTitle;
            public int repairContinueTokens = 4;
            public int totalTracksMaxStars = 168;
            public PaintJson[] paints = Array.Empty<PaintJson>();
            public UnderglowJson[] underglows = Array.Empty<UnderglowJson>();
            public NitroFlameJson[] nitroFlames = Array.Empty<NitroFlameJson>();
            public LeagueJson[] leagues = Array.Empty<LeagueJson>();
            public EconomyCatalogDef.ContractEntry[] contracts = Array.Empty<EconomyCatalogDef.ContractEntry>();
            public RoadPassTierDto[] roadPassTiers = Array.Empty<RoadPassTierDto>();
            public EconomyCatalogDef.DailyRewardEntry[] dailyCalendar = Array.Empty<EconomyCatalogDef.DailyRewardEntry>();
            public StoreProductDto[] storeProducts = Array.Empty<StoreProductDto>();
        }

        [Serializable]
        private sealed class PaintJson
        {
            public string id;
            public string name;
            public string colorHex;
            public string finishType;
            public int priceCash;
            public int priceTokens;
            public int unlockPassTier;
            public bool isVipExclusive;
            public string subtitle;
        }

        [Serializable]
        private sealed class UnderglowJson
        {
            public string id;
            public string name;
            public string colorHex;
            public float intensity = 1f;
            public int priceCash;
            public int priceTokens;
            public bool isVipExclusive;
        }

        [Serializable]
        private sealed class NitroFlameJson
        {
            public string id;
            public string name;
            public string coreColorHex;
            public string outerColorHex;
            public int priceCash;
            public int priceTokens;
        }

        [Serializable]
        private sealed class LeagueJson
        {
            public string id;
            public string title;
            public int minRating;
            public string accentHex;
            public int weeklyTokenBonus;
        }
    }
}
