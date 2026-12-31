using System;
using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Gameplay.DataDefs
{
    /// <summary>
    /// ScriptableObject mirroring operators.json playable operator presets.
    /// </summary>
    [CreateAssetMenu(fileName = "OperatorDef", menuName = "SignalTrap/Data/Operator Def")]
    public sealed class OperatorDef : ScriptableObject
    {
        public int id;
        public string callsign = string.Empty;
        public string codename = string.Empty;
        public string perkSummary = string.Empty;
        public int price;
        public Color suitColor = Color.gray;
        public Color accentColor = Color.yellow;
        public int armorBonus;
        public float speedBonusMph;
        public float evasionMult = 1.0f;
        public float cashMult = 1.0f;
        public float impactMult = 1.0f;
    }

    /// <summary>
    /// ScriptableObject storing FMOD bank/event routing tables imported from audio_banks.json.
    /// </summary>
    [CreateAssetMenu(fileName = "AudioBankDef", menuName = "SignalTrap/Data/Audio Bank Def")]
    public sealed class AudioBankDef : ScriptableObject
    {
        [Serializable]
        public sealed class VehicleAudioEntry
        {
            public string engineConfig = string.Empty;
            public string fmodBank = string.Empty;
            public string eventPath = string.Empty;
            public string shiftEventPath = string.Empty;
            public string nitroEventPath = string.Empty;
            public bool isElectric;
            public bool isTwoStroke;
            public bool isHuman;
            public bool usedByPlayableVehicle;
            public string[] parameters = Array.Empty<string>();
        }

        [Serializable]
        public sealed class EnvironmentAudioEntry
        {
            public string biomeId = string.Empty;
            public string fmodBank = string.Empty;
            public string ambienceEventPath = string.Empty;
            public string weatherEventPath = string.Empty;
            public string surfaceTireEventPath = string.Empty;
            public string reverbSnapshotPath = string.Empty;
        }

        [Serializable]
        public sealed class NamedEventEntry
        {
            public string key = string.Empty;
            public string fmodBank = string.Empty;
            public string eventPath = string.Empty;
            public string notes = string.Empty;
        }

        public string[] masterBanks = Array.Empty<string>();
        public VehicleAudioEntry[] vehicles = Array.Empty<VehicleAudioEntry>();
        public EnvironmentAudioEntry[] environments = Array.Empty<EnvironmentAudioEntry>();
        public NamedEventEntry[] signalTrapEvents = Array.Empty<NamedEventEntry>();
        public NamedEventEntry[] pursuitEvents = Array.Empty<NamedEventEntry>();
        public NamedEventEntry[] uiEvents = Array.Empty<NamedEventEntry>();
    }

    /// <summary>
    /// ScriptableObject mirroring monetization.json paints, underglows, flames, leagues, pass, and store SKUs.
    /// </summary>
    [CreateAssetMenu(fileName = "EconomyCatalogDef", menuName = "SignalTrap/Data/Economy Catalog Def")]
    public sealed class EconomyCatalogDef : ScriptableObject
    {
        [Serializable]
        public sealed class LeagueEntry
        {
            public string id = string.Empty;
            public string title = string.Empty;
            public int minRating;
            public Color accentColor = Color.white;
            public int weeklyTokenBonus;
        }

        [Serializable]
        public sealed class ContractEntry
        {
            public string id = string.Empty;
            public string title = string.Empty;
            public string description = string.Empty;
            public int target;
            public int rewardCash;
            public int rewardTokens;
            public int rewardPassXp;
        }

        [Serializable]
        public sealed class DailyRewardEntry
        {
            public int dayIndex;
            public string label = string.Empty;
            public int rewardCash;
            public int rewardTokens;
            public int rewardPassXp;
            public bool highlight;
        }

        public string seasonTitle = "SEASON 1 // SIGNAL FURY";
        public int repairContinueTokens = 4;
        public int totalTracksMaxStars = 168;
        public PaintDefDto[] paints = Array.Empty<PaintDefDto>();
        public UnderglowDefDto[] underglows = Array.Empty<UnderglowDefDto>();
        public NitroFlameDefDto[] nitroFlames = Array.Empty<NitroFlameDefDto>();
        public LeagueEntry[] leagues = Array.Empty<LeagueEntry>();
        public ContractEntry[] contracts = Array.Empty<ContractEntry>();
        public RoadPassTierDto[] roadPassTiers = Array.Empty<RoadPassTierDto>();
        public DailyRewardEntry[] dailyCalendar = Array.Empty<DailyRewardEntry>();
        public StoreProductDto[] storeProducts = Array.Empty<StoreProductDto>();
    }
}
