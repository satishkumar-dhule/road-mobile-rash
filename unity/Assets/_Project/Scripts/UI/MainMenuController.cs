using System;
using System.Collections.Generic;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Services;
using UnityEngine;
using UnityEngine.UIElements;

namespace SignalTrap.UI
{
    [Serializable]
    public struct MenuSettingsState : IEquatable<MenuSettingsState>
    {
        public QualityTier QualityTier;
        public CameraPreset CameraPreset;
        public bool CalmMode;
        public bool UseMetricSpeed;

        public MenuSettingsState(
            QualityTier qualityTier,
            CameraPreset cameraPreset,
            bool calmMode,
            bool useMetricSpeed)
        {
            QualityTier = qualityTier;
            CameraPreset = cameraPreset;
            CalmMode = calmMode;
            UseMetricSpeed = useMetricSpeed;
        }

        public bool Equals(MenuSettingsState other)
        {
            return QualityTier == other.QualityTier
                && CameraPreset == other.CameraPreset
                && CalmMode == other.CalmMode
                && UseMetricSpeed == other.UseMetricSpeed;
        }

        public override bool Equals(object obj) => obj is MenuSettingsState other && Equals(other);

        public override int GetHashCode() => HashCode.Combine(QualityTier, CameraPreset, CalmMode, UseMetricSpeed);
    }

    public sealed class BiomeMenuItem
    {
        public string BiomeId = string.Empty;
        public string DisplayName = string.Empty;
        public string Subtitle = string.Empty;
        public BiomeDeliveryTier DeliveryTier = BiomeDeliveryTier.InstallTime;
        public BiomeDownloadState DownloadState = BiomeDownloadState.Ready;
        public long DownloadBytes;
        public float Progress = 1f;
    }

    /// <summary>
    /// UI Toolkit controller for MainMenu.uxml.
    /// Exposes clean C# events and state/binding methods so Wave 2 flow bridges
    /// connect Menu UI to GameFlow/Addressables without assembly coupling.
    /// </summary>
    [RequireComponent(typeof(UIDocument))]
    public sealed class MainMenuController : MonoBehaviour
    {
        private sealed class BiomeCardWidgets
        {
            public string BiomeId;
            public Button CardButton;
            public Label TitleLabel;
            public Label SubLabel;
            public Label BadgeLabel;
            public BiomeMenuItem Item;
        }

        private UIDocument _document;
        private VisualElement _menuRoot;
        private Label _qualityStatusLabel;
        private Button _qualityCycleButton;
        private Button _settingsButton;
        private ScrollView _biomeScroll;
        private VisualElement _biomeCardsRow;
        private Button _garageButton;
        private Button _playButton;
        private VisualElement _settingsOverlay;
        private Button _settingsCloseButton;
        private Button _settingTierButton;
        private Button _settingCamButton;
        private Button _settingCalmButton;
        private Button _settingUnitButton;

        private readonly List<BiomeMenuItem> _biomes = new List<BiomeMenuItem>(8);
        private readonly Dictionary<string, BiomeCardWidgets> _cardLookup = new Dictionary<string, BiomeCardWidgets>(8, StringComparer.Ordinal);

        private string _selectedBiomeId = string.Empty;
        private MenuSettingsState _settings = new MenuSettingsState(
            QualityTier.Balanced,
            CameraPreset.LiveCam,
            calmMode: false,
            useMetricSpeed: true);
        private bool _settingsOpen;
        private bool _isPortrait;
        private bool _isBound;

        public string SelectedBiomeId => _selectedBiomeId;
        public MenuSettingsState CurrentSettings => _settings;
        public bool IsSettingsOpen => _settingsOpen;
        public bool IsPortrait => _isPortrait;

        public event Action PlayRequested;
        public event Action GarageRequested;
        public event Action<string> SelectBiomeRequested;
        public event Action<QualityTier> CycleQualityRequested;
        public event Action<string> DownloadBiomeRequested;
        public event Action<MenuSettingsState> SettingsChanged;

        private void Awake()
        {
            _document = GetComponent<UIDocument>();
        }

        private void OnEnable()
        {
            Rebind();
        }

        private void OnDisable()
        {
            UnbindEvents();
        }

        public void Rebind()
        {
            if (_document == null)
            {
                _document = GetComponent<UIDocument>();
            }

            UnbindEvents();

            VisualElement root = _document != null ? _document.rootVisualElement : null;
            if (root == null)
            {
                _isBound = false;
                return;
            }

            _menuRoot = root.Q<VisualElement>("menu-root") ?? root;
            _qualityStatusLabel = root.Q<Label>("menu-quality-label");
            _qualityCycleButton = root.Q<Button>("btn-quality-cycle");
            _settingsButton = root.Q<Button>("btn-settings");
            _biomeScroll = root.Q<ScrollView>("biome-scroll");
            _biomeCardsRow = root.Q<VisualElement>("biome-cards-row");
            _garageButton = root.Q<Button>("btn-garage");
            _playButton = root.Q<Button>("btn-play");
            _settingsOverlay = root.Q<VisualElement>("settings-overlay");
            _settingsCloseButton = root.Q<Button>("btn-settings-close");
            _settingTierButton = root.Q<Button>("btn-setting-tier");
            _settingCamButton = root.Q<Button>("btn-setting-cam");
            _settingCalmButton = root.Q<Button>("btn-setting-calm");
            _settingUnitButton = root.Q<Button>("btn-setting-unit");

            BindEvents();
            _isBound = true;

            EvaluateOrientation(_menuRoot.layout);
            RefreshSettingsLabels();
            SetSettingsOpen(_settingsOpen);
            RebuildBiomeCards();
        }

        public void BindBiomes(
            IReadOnlyList<BiomeDef> biomes,
            AddressablesBiomeLoader loader = null,
            string selectedBiomeId = null)
        {
            _biomes.Clear();
            if (biomes != null)
            {
                for (int i = 0; i < biomes.Count; i++)
                {
                    BiomeDef def = biomes[i];
                    if (def == null || string.IsNullOrEmpty(def.id))
                    {
                        continue;
                    }

                    BiomeDeliveryTier deliveryTier = ParseDeliveryTier(def.padDeliveryMode);
                    BiomeDownloadState downloadState = BiomeDownloadState.Ready;
                    long downloadBytes = 0L;
                    float progress = 1f;

                    if (loader != null)
                    {
                        BiomePackStatus status = loader.GetStatus(def.id);
                        deliveryTier = status.deliveryTier;
                        downloadState = status.state;
                        downloadBytes = status.downloadBytes;
                        progress = status.progress;
                    }
                    else if (deliveryTier != BiomeDeliveryTier.InstallTime)
                    {
                        downloadState = BiomeDownloadState.NotDownloaded;
                        progress = 0f;
                    }

                    _biomes.Add(new BiomeMenuItem
                    {
                        BiomeId = def.id,
                        DisplayName = string.IsNullOrWhiteSpace(def.displayName) ? def.id : def.displayName,
                        Subtitle = BuildBiomeSubtitle(def),
                        DeliveryTier = deliveryTier,
                        DownloadState = downloadState,
                        DownloadBytes = downloadBytes,
                        Progress = progress
                    });
                }
            }

            ResolveInitialBiomeSelection(selectedBiomeId);
            RebuildBiomeCards();
        }

        public void BindBiomes(IReadOnlyList<BiomeMenuItem> items, string selectedBiomeId = null)
        {
            _biomes.Clear();
            if (items != null)
            {
                for (int i = 0; i < items.Count; i++)
                {
                    BiomeMenuItem item = items[i];
                    if (item != null && !string.IsNullOrEmpty(item.BiomeId))
                    {
                        _biomes.Add(item);
                    }
                }
            }

            ResolveInitialBiomeSelection(selectedBiomeId);
            RebuildBiomeCards();
        }

        public void SelectBiome(string biomeId)
        {
            if (string.IsNullOrEmpty(biomeId))
            {
                return;
            }

            _selectedBiomeId = biomeId;
            UpdateBiomeSelectionVisuals();
        }

        public void UpdateBiomeStatus(string biomeId, BiomePackStatus status)
        {
            if (status == null)
            {
                return;
            }

            UpdateBiomeStatus(biomeId, status.state, status.progress, status.downloadBytes);
        }

        public void UpdateBiomeStatus(
            string biomeId,
            BiomeDownloadState state,
            float progress,
            long downloadBytes = 0L)
        {
            if (string.IsNullOrEmpty(biomeId))
            {
                return;
            }

            for (int i = 0; i < _biomes.Count; i++)
            {
                if (string.Equals(_biomes[i].BiomeId, biomeId, StringComparison.Ordinal))
                {
                    _biomes[i].DownloadState = state;
                    _biomes[i].Progress = Mathf.Clamp01(progress);
                    if (downloadBytes > 0L)
                    {
                        _biomes[i].DownloadBytes = downloadBytes;
                    }
                    break;
                }
            }

            if (_cardLookup.TryGetValue(biomeId, out BiomeCardWidgets widgets))
            {
                ApplyBadgeState(widgets.BadgeLabel, widgets.Item);
            }
        }

        public void SetState(MenuSettingsState state)
        {
            _settings = state;
            RefreshSettingsLabels();
        }

        public void SetState(
            QualityTier tier,
            CameraPreset cameraPreset,
            bool calmMode,
            bool useMetricSpeed)
        {
            SetState(new MenuSettingsState(tier, cameraPreset, calmMode, useMetricSpeed));
        }

        public void SetQualityTier(QualityTier tier)
        {
            _settings.QualityTier = tier;
            RefreshSettingsLabels();
        }

        public void SetSettingsOpen(bool isOpen)
        {
            _settingsOpen = isOpen;
            if (_settingsOverlay != null)
            {
                _settingsOverlay.EnableInClassList("hidden", !isOpen);
            }
        }

        public void SetPortraitLayout(bool isPortrait)
        {
            _isPortrait = isPortrait;
            if (_menuRoot != null)
            {
                _menuRoot.EnableInClassList("is-portrait", isPortrait);
            }
        }

        private void BindEvents()
        {
            if (_menuRoot != null)
            {
                _menuRoot.RegisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_qualityCycleButton != null)
            {
                _qualityCycleButton.clicked += OnCycleQualityClicked;
            }
            if (_settingsButton != null)
            {
                _settingsButton.clicked += OnOpenSettingsClicked;
            }
            if (_settingsCloseButton != null)
            {
                _settingsCloseButton.clicked += OnCloseSettingsClicked;
            }
            if (_settingTierButton != null)
            {
                _settingTierButton.clicked += OnCycleQualityClicked;
            }
            if (_settingCamButton != null)
            {
                _settingCamButton.clicked += OnCycleCameraClicked;
            }
            if (_settingCalmButton != null)
            {
                _settingCalmButton.clicked += OnToggleCalmClicked;
            }
            if (_settingUnitButton != null)
            {
                _settingUnitButton.clicked += OnToggleUnitClicked;
            }
            if (_garageButton != null)
            {
                _garageButton.clicked += OnGarageClicked;
            }
            if (_playButton != null)
            {
                _playButton.clicked += OnPlayClicked;
            }
        }

        private void UnbindEvents()
        {
            if (_menuRoot != null)
            {
                _menuRoot.UnregisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_qualityCycleButton != null)
            {
                _qualityCycleButton.clicked -= OnCycleQualityClicked;
            }
            if (_settingsButton != null)
            {
                _settingsButton.clicked -= OnOpenSettingsClicked;
            }
            if (_settingsCloseButton != null)
            {
                _settingsCloseButton.clicked -= OnCloseSettingsClicked;
            }
            if (_settingTierButton != null)
            {
                _settingTierButton.clicked -= OnCycleQualityClicked;
            }
            if (_settingCamButton != null)
            {
                _settingCamButton.clicked -= OnCycleCameraClicked;
            }
            if (_settingCalmButton != null)
            {
                _settingCalmButton.clicked -= OnToggleCalmClicked;
            }
            if (_settingUnitButton != null)
            {
                _settingUnitButton.clicked -= OnToggleUnitClicked;
            }
            if (_garageButton != null)
            {
                _garageButton.clicked -= OnGarageClicked;
            }
            if (_playButton != null)
            {
                _playButton.clicked -= OnPlayClicked;
            }

            _isBound = false;
        }

        private void OnRootGeometryChanged(GeometryChangedEvent evt)
        {
            EvaluateOrientation(evt.newRect);
        }

        private void EvaluateOrientation(Rect rect)
        {
            bool portrait = rect.width > 0f && rect.height > 0f
                ? rect.height > rect.width
                : Screen.height > Screen.width;
            SetPortraitLayout(portrait);
        }

        private void OnPlayClicked() => PlayRequested?.Invoke();

        private void OnGarageClicked() => GarageRequested?.Invoke();

        private void OnOpenSettingsClicked() => SetSettingsOpen(true);

        private void OnCloseSettingsClicked() => SetSettingsOpen(false);

        private void OnCycleQualityClicked()
        {
            QualityTier next = _settings.QualityTier switch
            {
                QualityTier.Low => QualityTier.Balanced,
                QualityTier.Balanced => QualityTier.UltraLive,
                _ => QualityTier.Low
            };

            _settings.QualityTier = next;
            RefreshSettingsLabels();
            CycleQualityRequested?.Invoke(next);
            SettingsChanged?.Invoke(_settings);
        }

        private void OnCycleCameraClicked()
        {
            CameraPreset next = _settings.CameraPreset switch
            {
                CameraPreset.LiveCam => CameraPreset.DriverPov,
                CameraPreset.DriverPov => CameraPreset.SpeedCam,
                CameraPreset.SpeedCam => CameraPreset.ArcadeChase,
                _ => CameraPreset.LiveCam
            };

            _settings.CameraPreset = next;
            RefreshSettingsLabels();
            SettingsChanged?.Invoke(_settings);
        }

        private void OnToggleCalmClicked()
        {
            _settings.CalmMode = !_settings.CalmMode;
            RefreshSettingsLabels();
            SettingsChanged?.Invoke(_settings);
        }

        private void OnToggleUnitClicked()
        {
            _settings.UseMetricSpeed = !_settings.UseMetricSpeed;
            RefreshSettingsLabels();
            SettingsChanged?.Invoke(_settings);
        }

        private void RefreshSettingsLabels()
        {
            string fullTierName;
            string shortTierName;
            switch (_settings.QualityTier)
            {
                case QualityTier.Low:
                    fullTierName = "LOW";
                    shortTierName = "LOW";
                    break;
                case QualityTier.UltraLive:
                    fullTierName = "ULTRA LIVE";
                    shortTierName = "ULTRA";
                    break;
                default:
                    fullTierName = "BALANCED";
                    shortTierName = "BAL";
                    break;
            }

            if (_qualityStatusLabel != null)
            {
                _qualityStatusLabel.text = $"URP FORWARD+ • {fullTierName}";
            }
            if (_qualityCycleButton != null)
            {
                _qualityCycleButton.text = $"TIER: {shortTierName}";
            }
            if (_settingTierButton != null)
            {
                _settingTierButton.text = fullTierName;
            }
            if (_settingCamButton != null)
            {
                _settingCamButton.text = FormatCameraPreset(_settings.CameraPreset);
            }
            if (_settingCalmButton != null)
            {
                _settingCalmButton.text = _settings.CalmMode ? "ON" : "OFF";
            }
            if (_settingUnitButton != null)
            {
                _settingUnitButton.text = _settings.UseMetricSpeed ? "KM/H" : "MPH";
            }
        }

        private void ResolveInitialBiomeSelection(string requestedId)
        {
            if (!string.IsNullOrEmpty(requestedId))
            {
                for (int i = 0; i < _biomes.Count; i++)
                {
                    if (string.Equals(_biomes[i].BiomeId, requestedId, StringComparison.Ordinal))
                    {
                        _selectedBiomeId = requestedId;
                        return;
                    }
                }
            }

            _selectedBiomeId = _biomes.Count > 0 ? _biomes[0].BiomeId : string.Empty;
        }

        private void RebuildBiomeCards()
        {
            if (!_isBound || _biomeCardsRow == null)
            {
                return;
            }

            _biomeCardsRow.Clear();
            _cardLookup.Clear();

            for (int i = 0; i < _biomes.Count; i++)
            {
                BiomeMenuItem item = _biomes[i];
                var cardBtn = new Button();
                cardBtn.AddToClassList("biome-card");
                cardBtn.EnableInClassList("is-selected", string.Equals(item.BiomeId, _selectedBiomeId, StringComparison.Ordinal));
                cardBtn.text = string.Empty;

                var titleLabel = new Label(item.DisplayName.ToUpperInvariant());
                titleLabel.AddToClassList("biome-card-title");
                titleLabel.pickingMode = PickingMode.Ignore;

                var subLabel = new Label(item.Subtitle);
                subLabel.AddToClassList("biome-card-sub");
                subLabel.pickingMode = PickingMode.Ignore;

                var badgeLabel = new Label();
                badgeLabel.AddToClassList("download-badge");
                ApplyBadgeState(badgeLabel, item);

                string capturedId = item.BiomeId;
                badgeLabel.RegisterCallback<ClickEvent>(evt =>
                {
                    if (item.DownloadState == BiomeDownloadState.NotDownloaded
                        || item.DownloadState == BiomeDownloadState.Error)
                    {
                        evt.StopPropagation();
                        DownloadBiomeRequested?.Invoke(capturedId);
                    }
                });

                cardBtn.clicked += () => OnBiomeCardClicked(capturedId);

                cardBtn.Add(titleLabel);
                cardBtn.Add(subLabel);
                cardBtn.Add(badgeLabel);
                _biomeCardsRow.Add(cardBtn);

                _cardLookup[item.BiomeId] = new BiomeCardWidgets
                {
                    BiomeId = item.BiomeId,
                    CardButton = cardBtn,
                    TitleLabel = titleLabel,
                    SubLabel = subLabel,
                    BadgeLabel = badgeLabel,
                    Item = item
                };
            }
        }

        private void OnBiomeCardClicked(string biomeId)
        {
            SelectBiome(biomeId);
            SelectBiomeRequested?.Invoke(biomeId);

            if (_cardLookup.TryGetValue(biomeId, out BiomeCardWidgets widgets)
                && (widgets.Item.DownloadState == BiomeDownloadState.NotDownloaded
                    || widgets.Item.DownloadState == BiomeDownloadState.Error))
            {
                DownloadBiomeRequested?.Invoke(biomeId);
            }
        }

        private void UpdateBiomeSelectionVisuals()
        {
            foreach (KeyValuePair<string, BiomeCardWidgets> kvp in _cardLookup)
            {
                bool selected = string.Equals(kvp.Key, _selectedBiomeId, StringComparison.Ordinal);
                kvp.Value.CardButton.EnableInClassList("is-selected", selected);
            }
        }

        private static void ApplyBadgeState(Label badge, BiomeMenuItem item)
        {
            if (badge == null || item == null)
            {
                return;
            }

            badge.EnableInClassList("is-pending",
                item.DownloadState == BiomeDownloadState.NotDownloaded || item.DownloadState == BiomeDownloadState.Error);
            badge.EnableInClassList("is-downloading",
                item.DownloadState == BiomeDownloadState.Downloading);

            switch (item.DownloadState)
            {
                case BiomeDownloadState.Ready:
                    badge.text = item.DeliveryTier == BiomeDeliveryTier.InstallTime ? "INCLUDED" : "READY";
                    break;
                case BiomeDownloadState.Downloading:
                    int pct = Mathf.Clamp(Mathf.RoundToInt(item.Progress * 100f), 0, 100);
                    badge.text = $"DL {pct}%";
                    break;
                case BiomeDownloadState.Error:
                    badge.text = "RETRY DL";
                    break;
                default:
                    if (item.DownloadBytes > 0L)
                    {
                        float mb = item.DownloadBytes / (1024f * 1024f);
                        badge.text = mb >= 1f ? $"GET • {mb:0} MB" : "GET PACK";
                    }
                    else
                    {
                        badge.text = "GET PACK";
                    }
                    break;
            }
        }

        private static BiomeDeliveryTier ParseDeliveryTier(string padDeliveryMode)
        {
            if (string.IsNullOrEmpty(padDeliveryMode))
            {
                return BiomeDeliveryTier.InstallTime;
            }

            if (padDeliveryMode.IndexOf("fast", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                return BiomeDeliveryTier.FastFollow;
            }

            if (padDeliveryMode.IndexOf("demand", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                return BiomeDeliveryTier.OnDemand;
            }

            return BiomeDeliveryTier.InstallTime;
        }

        private static string BuildBiomeSubtitle(BiomeDef def)
        {
            string timeTag = def.isNight ? "NIGHT" : "DAY";
            string weatherTag = def.weatherType.ToString().ToUpperInvariant();
            string trafficTag = def.isLeftHandTraffic ? "LHT" : "RHT";
            return $"{weatherTag} • {timeTag} • {trafficTag}";
        }

        private static string FormatCameraPreset(CameraPreset preset)
        {
            switch (preset)
            {
                case CameraPreset.DriverPov:
                    return "DRIVER POV";
                case CameraPreset.SpeedCam:
                    return "SPEED CAM";
                case CameraPreset.ArcadeChase:
                    return "ARCADE";
                default:
                    return "LIVE CAM";
            }
        }
    }
}
