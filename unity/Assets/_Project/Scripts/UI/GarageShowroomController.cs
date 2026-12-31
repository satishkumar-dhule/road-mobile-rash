using System;
using System.Collections.Generic;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Services;
using UnityEngine;
using UnityEngine.UIElements;

namespace SignalTrap.UI
{
    public enum GarageCosmeticTab
    {
        Paint = 0,
        Underglow = 1,
        Flames = 2
    }

    /// <summary>
    /// UI Toolkit controller for GarageShowroom.uxml.
    /// Manages dynamic vehicle cards, spec bars, Paint/Underglow/Flames swatches,
    /// wallet display, EconomyService buy/equip flows, and turntable preview events.
    /// </summary>
    [RequireComponent(typeof(UIDocument))]
    public sealed class GarageShowroomController : MonoBehaviour
    {
        private const float MaxTopSpeedStat = 220f;
        private const float MaxAccelStat = 120f;
        private const float MaxHandlingStat = 1.60f;
        private const float MaxArmorStat = 350f;

        private sealed class CarCardWidgets
        {
            public int VehicleId;
            public Button CardButton;
            public Label TitleLabel;
            public Label MetaLabel;
        }

        private sealed class ChipWidgets
        {
            public string ItemId;
            public Button ChipButton;
        }

        private UIDocument _document;
        private VisualElement _garageRoot;
        private Button _backButton;
        private Label _classLabel;
        private Label _carNameLabel;
        private Label _walletCashLabel;
        private Label _walletTokensLabel;

        private VisualElement _statSpeedFill;
        private Label _statSpeedVal;
        private VisualElement _statAccelFill;
        private Label _statAccelVal;
        private VisualElement _statHandlingFill;
        private Label _statHandlingVal;
        private VisualElement _statArmorFill;
        private Label _statArmorVal;

        private Button _tabPaintButton;
        private Button _tabUnderglowButton;
        private Button _tabFlamesButton;
        private VisualElement _chipsContainer;
        private Label _selectedCosmeticLabel;

        private ScrollView _carSelectorScroll;
        private VisualElement _carSelectorStrip;
        private Button _primaryActionButton;
        private Button _raceNowButton;

        private readonly List<VehicleDefDto> _vehicles = new List<VehicleDefDto>(18);
        private readonly List<PaintDefDto> _paints = new List<PaintDefDto>(12);
        private readonly List<UnderglowDefDto> _underglows = new List<UnderglowDefDto>(8);
        private readonly List<NitroFlameDefDto> _flames = new List<NitroFlameDefDto>(8);

        private readonly List<CarCardWidgets> _carCards = new List<CarCardWidgets>(18);
        private readonly List<ChipWidgets> _activeChips = new List<ChipWidgets>(12);

        private EconomyService _economyService;
        private ProgressionStore _progressionStore;

        private GarageCosmeticTab _activeTab = GarageCosmeticTab.Paint;
        private int _previewVehicleId;
        private string _previewPaintId = "stock";
        private string _previewUnderglowId = "none";
        private string _previewFlameId = "stock";
        private bool _isBound;
        private bool _isPortrait;

        public GarageCosmeticTab ActiveTab => _activeTab;
        public int PreviewVehicleId => _previewVehicleId;
        public string PreviewPaintId => _previewPaintId;
        public string PreviewUnderglowId => _previewUnderglowId;
        public string PreviewFlameId => _previewFlameId;
        public bool IsPortrait => _isPortrait;

        public event Action BackRequested;
        public event Action RaceRequested;
        public event Action<VehicleDefDto> VehiclePreviewChanged;
        public event Action<PaintDefDto> PaintPreviewChanged;
        public event Action<UnderglowDefDto> UnderglowPreviewChanged;
        public event Action<NitroFlameDefDto> FlamePreviewChanged;
        public event Action RevFlameRequested;
        public event Action<int> VehicleEquipped;
        public event Action<string> PurchaseSucceeded;
        public event Action<string> PurchaseFailed;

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
            UnsubscribeStore();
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

            _garageRoot = root.Q<VisualElement>("garage-root") ?? root;
            _backButton = root.Q<Button>("btn-garage-back");
            _classLabel = root.Q<Label>("garage-class-label");
            _carNameLabel = root.Q<Label>("garage-car-name");
            _walletCashLabel = root.Q<Label>("wallet-cash");
            _walletTokensLabel = root.Q<Label>("wallet-tokens");

            _statSpeedFill = root.Q<VisualElement>("stat-speed-fill");
            _statSpeedVal = root.Q<Label>("stat-speed-val");
            _statAccelFill = root.Q<VisualElement>("stat-accel-fill");
            _statAccelVal = root.Q<Label>("stat-accel-val");
            _statHandlingFill = root.Q<VisualElement>("stat-handling-fill");
            _statHandlingVal = root.Q<Label>("stat-handling-val");
            _statArmorFill = root.Q<VisualElement>("stat-armor-fill");
            _statArmorVal = root.Q<Label>("stat-armor-val");

            _tabPaintButton = root.Q<Button>("tab-paint");
            _tabUnderglowButton = root.Q<Button>("tab-underglow");
            _tabFlamesButton = root.Q<Button>("tab-flames");
            _chipsContainer = root.Q<VisualElement>("chips-container");
            _selectedCosmeticLabel = root.Q<Label>("selected-cosmetic-label");

            _carSelectorScroll = root.Q<ScrollView>("car-selector-scroll");
            _carSelectorStrip = root.Q<VisualElement>("car-selector-strip");
            _primaryActionButton = root.Q<Button>("btn-primary-action");
            _raceNowButton = root.Q<Button>("btn-race-now");

            BindEvents();
            SubscribeStore();
            _isBound = true;

            EvaluateOrientation(_garageRoot.layout);
            RefreshAll();
        }

        public void BindCatalog(
            IReadOnlyList<VehicleDef> vehicles,
            EconomyCatalogDef economyCatalog,
            EconomyService economyService,
            ProgressionStore progressionStore)
        {
            var dtos = new List<VehicleDefDto>(vehicles != null ? vehicles.Count : 0);
            if (vehicles != null)
            {
                for (int i = 0; i < vehicles.Count; i++)
                {
                    if (vehicles[i] != null)
                    {
                        dtos.Add(vehicles[i].ToDto());
                    }
                }
            }

            PaintDefDto[] paints = economyCatalog != null ? economyCatalog.paints : Array.Empty<PaintDefDto>();
            UnderglowDefDto[] underglows = economyCatalog != null ? economyCatalog.underglows : Array.Empty<UnderglowDefDto>();
            NitroFlameDefDto[] flames = economyCatalog != null ? economyCatalog.nitroFlames : Array.Empty<NitroFlameDefDto>();

            BindCatalog(dtos, paints, underglows, flames, economyService, progressionStore);
        }

        public void BindCatalog(
            IReadOnlyList<VehicleDefDto> vehicles,
            PaintDefDto[] paints,
            UnderglowDefDto[] underglows,
            NitroFlameDefDto[] flames,
            EconomyService economyService,
            ProgressionStore progressionStore)
        {
            UnsubscribeStore();

            _economyService = economyService;
            _progressionStore = progressionStore;

            _vehicles.Clear();
            if (vehicles != null)
            {
                for (int i = 0; i < vehicles.Count; i++)
                {
                    if (vehicles[i] != null)
                    {
                        _vehicles.Add(vehicles[i]);
                    }
                }
            }

            _paints.Clear();
            if (paints != null)
            {
                for (int i = 0; i < paints.Length; i++)
                {
                    if (paints[i] != null)
                    {
                        _paints.Add(paints[i]);
                    }
                }
            }

            _underglows.Clear();
            if (underglows != null)
            {
                for (int i = 0; i < underglows.Length; i++)
                {
                    if (underglows[i] != null)
                    {
                        _underglows.Add(underglows[i]);
                    }
                }
            }

            _flames.Clear();
            if (flames != null)
            {
                for (int i = 0; i < flames.Length; i++)
                {
                    if (flames[i] != null)
                    {
                        _flames.Add(flames[i]);
                    }
                }
            }

            if (_progressionStore != null && _progressionStore.Data != null)
            {
                _previewVehicleId = _progressionStore.Data.selectedVehicleId;
                _previewPaintId = _progressionStore.Data.selectedPaintId;
                _previewUnderglowId = _progressionStore.Data.selectedUnderglowId;
                _previewFlameId = _progressionStore.Data.selectedFlameId;
            }
            else
            {
                _previewVehicleId = _vehicles.Count > 0 ? _vehicles[0].id : 0;
                _previewPaintId = _paints.Count > 0 ? _paints[0].id : "stock";
                _previewUnderglowId = _underglows.Count > 0 ? _underglows[0].id : "none";
                _previewFlameId = _flames.Count > 0 ? _flames[0].id : "stock";
            }

            SubscribeStore();
            RefreshAll();
        }

        public void SelectCosmeticTab(GarageCosmeticTab tab)
        {
            _activeTab = tab;
            UpdateTabVisuals();
            RebuildCosmeticChips();
            UpdateCosmeticCaption();
            UpdatePrimaryActionButton();
        }

        public void SelectVehicleForPreview(int vehicleId)
        {
            VehicleDefDto dto = FindVehicle(vehicleId);
            if (dto == null)
            {
                return;
            }

            _previewVehicleId = dto.id;
            UpdateVehicleHeaderAndSpecs(dto);
            UpdateCarCardSelectionVisuals();
            UpdatePrimaryActionButton();
            VehiclePreviewChanged?.Invoke(dto);
        }

        public void RefreshWallet(int cash, int tokens)
        {
            if (_walletCashLabel != null)
            {
                _walletCashLabel.text = $"${Mathf.Max(0, cash):N0}";
            }
            if (_walletTokensLabel != null)
            {
                _walletTokensLabel.text = Mathf.Max(0, tokens).ToString("N0");
            }
        }

        public void SetPortraitLayout(bool isPortrait)
        {
            _isPortrait = isPortrait;
            _garageRoot?.EnableInClassList("is-portrait", isPortrait);
        }

        private void RefreshAll()
        {
            if (!_isBound)
            {
                return;
            }

            RefreshWalletFromStore();
            RebuildCarCards();
            UpdateTabVisuals();
            RebuildCosmeticChips();

            VehicleDefDto activeVehicle = FindVehicle(_previewVehicleId);
            if (activeVehicle == null && _vehicles.Count > 0)
            {
                activeVehicle = _vehicles[0];
                _previewVehicleId = activeVehicle.id;
            }

            if (activeVehicle != null)
            {
                UpdateVehicleHeaderAndSpecs(activeVehicle);
            }

            UpdateCosmeticCaption();
            UpdatePrimaryActionButton();
        }

        private void RefreshWalletFromStore()
        {
            if (_progressionStore != null && _progressionStore.Data != null)
            {
                RefreshWallet(_progressionStore.Data.cash, _progressionStore.Data.tokens);
            }
        }

        private void BindEvents()
        {
            if (_garageRoot != null)
            {
                _garageRoot.RegisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_backButton != null)
            {
                _backButton.clicked += OnBackClicked;
            }
            if (_tabPaintButton != null)
            {
                _tabPaintButton.clicked += OnPaintTabClicked;
            }
            if (_tabUnderglowButton != null)
            {
                _tabUnderglowButton.clicked += OnUnderglowTabClicked;
            }
            if (_tabFlamesButton != null)
            {
                _tabFlamesButton.clicked += OnFlamesTabClicked;
            }
            if (_primaryActionButton != null)
            {
                _primaryActionButton.clicked += OnPrimaryActionClicked;
            }
            if (_raceNowButton != null)
            {
                _raceNowButton.clicked += OnRaceNowClicked;
            }
        }

        private void UnbindEvents()
        {
            if (_garageRoot != null)
            {
                _garageRoot.UnregisterCallback<GeometryChangedEvent>(OnRootGeometryChanged);
            }
            if (_backButton != null)
            {
                _backButton.clicked -= OnBackClicked;
            }
            if (_tabPaintButton != null)
            {
                _tabPaintButton.clicked -= OnPaintTabClicked;
            }
            if (_tabUnderglowButton != null)
            {
                _tabUnderglowButton.clicked -= OnUnderglowTabClicked;
            }
            if (_tabFlamesButton != null)
            {
                _tabFlamesButton.clicked -= OnFlamesTabClicked;
            }
            if (_primaryActionButton != null)
            {
                _primaryActionButton.clicked -= OnPrimaryActionClicked;
            }
            if (_raceNowButton != null)
            {
                _raceNowButton.clicked -= OnRaceNowClicked;
            }

            _isBound = false;
        }

        private void SubscribeStore()
        {
            if (_progressionStore != null)
            {
                _progressionStore.Changed -= OnProgressionChanged;
                _progressionStore.Changed += OnProgressionChanged;
            }
        }

        private void UnsubscribeStore()
        {
            if (_progressionStore != null)
            {
                _progressionStore.Changed -= OnProgressionChanged;
            }
        }

        private void OnProgressionChanged()
        {
            RefreshWalletFromStore();
            UpdateCarCardMetadata();
            UpdatePrimaryActionButton();
            UpdateCosmeticCaption();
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

        private void OnBackClicked() => BackRequested?.Invoke();
        private void OnRaceNowClicked() => RaceRequested?.Invoke();
        private void OnPaintTabClicked() => SelectCosmeticTab(GarageCosmeticTab.Paint);
        private void OnUnderglowTabClicked() => SelectCosmeticTab(GarageCosmeticTab.Underglow);
        private void OnFlamesTabClicked() => SelectCosmeticTab(GarageCosmeticTab.Flames);

        private void UpdateTabVisuals()
        {
            _tabPaintButton?.EnableInClassList("is-selected", _activeTab == GarageCosmeticTab.Paint);
            _tabUnderglowButton?.EnableInClassList("is-selected", _activeTab == GarageCosmeticTab.Underglow);
            _tabFlamesButton?.EnableInClassList("is-selected", _activeTab == GarageCosmeticTab.Flames);
        }

        private void RebuildCarCards()
        {
            if (_carSelectorStrip == null)
            {
                return;
            }

            _carSelectorStrip.Clear();
            _carCards.Clear();

            for (int i = 0; i < _vehicles.Count; i++)
            {
                VehicleDefDto vehicle = _vehicles[i];
                var cardBtn = new Button();
                cardBtn.AddToClassList("car-card");
                cardBtn.EnableInClassList("is-selected", vehicle.id == _previewVehicleId);
                cardBtn.text = string.Empty;

                var title = new Label(string.IsNullOrEmpty(vehicle.name) ? $"VEHICLE {vehicle.id}" : vehicle.name);
                title.AddToClassList("car-card-title");
                title.pickingMode = PickingMode.Ignore;

                var meta = new Label(GetVehicleCardMeta(vehicle));
                meta.AddToClassList("car-card-meta");
                meta.pickingMode = PickingMode.Ignore;

                int capturedId = vehicle.id;
                cardBtn.clicked += () => SelectVehicleForPreview(capturedId);

                cardBtn.Add(title);
                cardBtn.Add(meta);
                _carSelectorStrip.Add(cardBtn);

                _carCards.Add(new CarCardWidgets
                {
                    VehicleId = vehicle.id,
                    CardButton = cardBtn,
                    TitleLabel = title,
                    MetaLabel = meta
                });
            }
        }

        private void UpdateCarCardSelectionVisuals()
        {
            for (int i = 0; i < _carCards.Count; i++)
            {
                _carCards[i].CardButton.EnableInClassList("is-selected", _carCards[i].VehicleId == _previewVehicleId);
            }
        }

        private void UpdateCarCardMetadata()
        {
            for (int i = 0; i < _carCards.Count; i++)
            {
                VehicleDefDto vehicle = FindVehicle(_carCards[i].VehicleId);
                if (vehicle != null)
                {
                    _carCards[i].MetaLabel.text = GetVehicleCardMeta(vehicle);
                }
            }
        }

        private string GetVehicleCardMeta(VehicleDefDto vehicle)
        {
            PlayerSaveData data = _progressionStore != null ? _progressionStore.Data : null;
            if (data != null)
            {
                if (data.selectedVehicleId == vehicle.id)
                {
                    return "EQUIPPED";
                }
                if (data.OwnsVehicle(vehicle.id))
                {
                    return "OWNED";
                }
            }

            return vehicle.price <= 0 ? "FREE" : $"${vehicle.price:N0}";
        }

        private void UpdateVehicleHeaderAndSpecs(VehicleDefDto vehicle)
        {
            if (_classLabel != null)
            {
                string vClass = string.IsNullOrEmpty(vehicle.vehicleClass) ? "STREET" : vehicle.vehicleClass;
                string vKind = string.IsNullOrEmpty(vehicle.carKind) ? "SEDAN" : vehicle.carKind;
                string engine = string.IsNullOrEmpty(vehicle.engineConfig)
                    ? "INLINE-4"
                    : vehicle.engineConfig.Replace('_', '-');
                _classLabel.text = $"{vClass} {vKind} • {engine}";
            }

            if (_carNameLabel != null)
            {
                _carNameLabel.text = vehicle.name;
            }

            if (_statSpeedFill != null)
            {
                _statSpeedFill.style.width = Length.Percent(Mathf.Clamp01(vehicle.baseTopSpeed / MaxTopSpeedStat) * 100f);
            }
            if (_statSpeedVal != null)
            {
                _statSpeedVal.text = Mathf.RoundToInt(vehicle.baseTopSpeed).ToString();
            }

            if (_statAccelFill != null)
            {
                _statAccelFill.style.width = Length.Percent(Mathf.Clamp01(vehicle.baseAccel / MaxAccelStat) * 100f);
            }
            if (_statAccelVal != null)
            {
                _statAccelVal.text = Mathf.RoundToInt(vehicle.baseAccel).ToString();
            }

            if (_statHandlingFill != null)
            {
                _statHandlingFill.style.width = Length.Percent(Mathf.Clamp01(vehicle.baseHandling / MaxHandlingStat) * 100f);
            }
            if (_statHandlingVal != null)
            {
                _statHandlingVal.text = vehicle.baseHandling.ToString("0.00");
            }

            if (_statArmorFill != null)
            {
                _statArmorFill.style.width = Length.Percent(Mathf.Clamp01(vehicle.baseArmor / MaxArmorStat) * 100f);
            }
            if (_statArmorVal != null)
            {
                _statArmorVal.text = vehicle.baseArmor.ToString();
            }
        }

        private void RebuildCosmeticChips()
        {
            if (_chipsContainer == null)
            {
                return;
            }

            _chipsContainer.Clear();
            _activeChips.Clear();

            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                    for (int i = 0; i < _paints.Count; i++)
                    {
                        PaintDefDto paint = _paints[i];
                        AddChip(
                            paint.id,
                            UnpackSwatchColor(paint.colorHex, defaultToDark: false),
                            string.Equals(paint.id, _previewPaintId, StringComparison.Ordinal),
                            () => OnPaintChipClicked(paint));
                    }
                    break;

                case GarageCosmeticTab.Underglow:
                    for (int i = 0; i < _underglows.Count; i++)
                    {
                        UnderglowDefDto glow = _underglows[i];
                        AddChip(
                            glow.id,
                            UnpackSwatchColor(glow.colorHex, defaultToDark: true),
                            string.Equals(glow.id, _previewUnderglowId, StringComparison.Ordinal),
                            () => OnUnderglowChipClicked(glow));
                    }
                    break;

                case GarageCosmeticTab.Flames:
                    for (int i = 0; i < _flames.Count; i++)
                    {
                        NitroFlameDefDto flame = _flames[i];
                        AddChip(
                            flame.id,
                            UnpackSwatchColor(flame.outerColorHex, defaultToDark: false),
                            string.Equals(flame.id, _previewFlameId, StringComparison.Ordinal),
                            () => OnFlameChipClicked(flame));
                    }
                    break;
            }
        }

        private void AddChip(string id, Color swatchColor, bool isSelected, Action onClick)
        {
            var chip = new Button();
            chip.AddToClassList("finish-chip");
            chip.EnableInClassList("is-selected", isSelected);
            chip.text = string.Empty;
            chip.style.backgroundColor = swatchColor;
            chip.clicked += onClick;

            _chipsContainer.Add(chip);
            _activeChips.Add(new ChipWidgets { ItemId = id, ChipButton = chip });
        }

        private void UpdateChipSelectionVisuals(string selectedId)
        {
            for (int i = 0; i < _activeChips.Count; i++)
            {
                bool match = string.Equals(_activeChips[i].ItemId, selectedId, StringComparison.Ordinal);
                _activeChips[i].ChipButton.EnableInClassList("is-selected", match);
            }
        }

        private void OnPaintChipClicked(PaintDefDto paint)
        {
            _previewPaintId = paint.id;
            UpdateChipSelectionVisuals(paint.id);
            PaintPreviewChanged?.Invoke(paint);

            if (_progressionStore != null && _progressionStore.Data.OwnsPaint(paint.id))
            {
                _progressionStore.SelectPaint(paint.id);
            }

            UpdateCosmeticCaption();
            UpdatePrimaryActionButton();
        }

        private void OnUnderglowChipClicked(UnderglowDefDto glow)
        {
            _previewUnderglowId = glow.id;
            UpdateChipSelectionVisuals(glow.id);
            UnderglowPreviewChanged?.Invoke(glow);

            if (_progressionStore != null && _progressionStore.Data.OwnsUnderglow(glow.id))
            {
                _progressionStore.SelectUnderglow(glow.id);
            }

            UpdateCosmeticCaption();
            UpdatePrimaryActionButton();
        }

        private void OnFlameChipClicked(NitroFlameDefDto flame)
        {
            _previewFlameId = flame.id;
            UpdateChipSelectionVisuals(flame.id);
            FlamePreviewChanged?.Invoke(flame);
            RevFlameRequested?.Invoke();

            if (_progressionStore != null && _progressionStore.Data.OwnsFlame(flame.id))
            {
                _progressionStore.SelectFlame(flame.id);
            }

            UpdateCosmeticCaption();
            UpdatePrimaryActionButton();
        }

        private void UpdateCosmeticCaption()
        {
            if (_selectedCosmeticLabel == null)
            {
                return;
            }

            PlayerSaveData data = _progressionStore != null ? _progressionStore.Data : null;

            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                {
                    PaintDefDto paint = FindPaint(_previewPaintId);
                    if (paint == null)
                    {
                        _selectedCosmeticLabel.text = "FACTORY SPEC";
                        return;
                    }
                    string status = FormatCosmeticStatus(
                        data != null && data.OwnsPaint(paint.id),
                        data != null && string.Equals(data.selectedPaintId, paint.id, StringComparison.Ordinal),
                        paint.priceCash,
                        paint.priceTokens,
                        paint.isVipExclusive);
                    _selectedCosmeticLabel.text = $"{paint.name} • {status}";
                    break;
                }
                case GarageCosmeticTab.Underglow:
                {
                    UnderglowDefDto glow = FindUnderglow(_previewUnderglowId);
                    if (glow == null)
                    {
                        _selectedCosmeticLabel.text = "STOCK / OFF";
                        return;
                    }
                    string status = FormatCosmeticStatus(
                        data != null && data.OwnsUnderglow(glow.id),
                        data != null && string.Equals(data.selectedUnderglowId, glow.id, StringComparison.Ordinal),
                        glow.priceCash,
                        glow.priceTokens,
                        glow.isVipExclusive);
                    _selectedCosmeticLabel.text = $"{glow.name} • {status}";
                    break;
                }
                case GarageCosmeticTab.Flames:
                {
                    NitroFlameDefDto flame = FindFlame(_previewFlameId);
                    if (flame == null)
                    {
                        _selectedCosmeticLabel.text = "STOCK FLAME";
                        return;
                    }
                    string status = FormatCosmeticStatus(
                        data != null && data.OwnsFlame(flame.id),
                        data != null && string.Equals(data.selectedFlameId, flame.id, StringComparison.Ordinal),
                        flame.priceCash,
                        flame.priceTokens,
                        isVipExclusive: false);
                    _selectedCosmeticLabel.text = $"{flame.name} • {status}";
                    break;
                }
            }
        }

        private void UpdatePrimaryActionButton()
        {
            if (_primaryActionButton == null)
            {
                return;
            }

            PlayerSaveData data = _progressionStore != null ? _progressionStore.Data : null;
            VehicleDefDto vehicle = FindVehicle(_previewVehicleId);

            if (data == null || vehicle == null)
            {
                _primaryActionButton.text = "EQUIPPED";
                return;
            }

            if (!data.OwnsVehicle(vehicle.id))
            {
                _primaryActionButton.text = vehicle.price <= 0 ? "CLAIM CAR" : $"BUY ${vehicle.price:N0}";
                return;
            }

            if (TryGetUnownedActiveCosmeticLabel(data, out string cosmeticBuyLabel))
            {
                _primaryActionButton.text = cosmeticBuyLabel;
                return;
            }

            if (data.selectedVehicleId != vehicle.id)
            {
                _primaryActionButton.text = "EQUIP CAR";
                return;
            }

            if (IsActiveCosmeticEquippable(data))
            {
                _primaryActionButton.text = "EQUIP";
                return;
            }

            _primaryActionButton.text = "EQUIPPED";
        }

        private void OnPrimaryActionClicked()
        {
            if (_progressionStore == null || _progressionStore.Data == null)
            {
                return;
            }

            PlayerSaveData data = _progressionStore.Data;
            VehicleDefDto vehicle = FindVehicle(_previewVehicleId);
            if (vehicle == null)
            {
                return;
            }

            // 1. Purchase vehicle if unowned
            if (!data.OwnsVehicle(vehicle.id))
            {
                if (_economyService != null && _economyService.TryPurchaseVehicle(vehicle))
                {
                    _progressionStore.SelectVehicle(vehicle.id);
                    VehicleEquipped?.Invoke(vehicle.id);
                    PurchaseSucceeded?.Invoke(vehicle.name);
                }
                else
                {
                    PurchaseFailed?.Invoke("INSUFFICIENT CASH");
                }
                return;
            }

            // 2. Purchase previewed cosmetic on active tab if unowned
            if (TryPurchasePreviewedCosmetic(data))
            {
                return;
            }

            // 3. Equip vehicle if not currently equipped
            if (data.selectedVehicleId != vehicle.id)
            {
                _progressionStore.SelectVehicle(vehicle.id);
                VehicleEquipped?.Invoke(vehicle.id);
                return;
            }

            // 4. Equip owned cosmetic if not currently equipped
            EquipPreviewedCosmeticIfOwned(data);
        }

        private bool TryPurchasePreviewedCosmetic(PlayerSaveData data)
        {
            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                {
                    PaintDefDto paint = FindPaint(_previewPaintId);
                    if (paint != null && !data.OwnsPaint(paint.id))
                    {
                        if (paint.isVipExclusive && !data.vipActive)
                        {
                            PurchaseFailed?.Invoke("VIP EXCLUSIVE");
                            return true;
                        }
                        if (_economyService != null && _economyService.TryPurchasePaint(paint))
                        {
                            _progressionStore.SelectPaint(paint.id);
                            PurchaseSucceeded?.Invoke(paint.name);
                        }
                        else
                        {
                            PurchaseFailed?.Invoke("INSUFFICIENT FUNDS");
                        }
                        return true;
                    }
                    break;
                }
                case GarageCosmeticTab.Underglow:
                {
                    UnderglowDefDto glow = FindUnderglow(_previewUnderglowId);
                    if (glow != null && !data.OwnsUnderglow(glow.id))
                    {
                        if (glow.isVipExclusive && !data.vipActive)
                        {
                            PurchaseFailed?.Invoke("VIP EXCLUSIVE");
                            return true;
                        }
                        if (_economyService != null && _economyService.TryPurchaseUnderglow(glow))
                        {
                            _progressionStore.SelectUnderglow(glow.id);
                            PurchaseSucceeded?.Invoke(glow.name);
                        }
                        else
                        {
                            PurchaseFailed?.Invoke("INSUFFICIENT FUNDS");
                        }
                        return true;
                    }
                    break;
                }
                case GarageCosmeticTab.Flames:
                {
                    NitroFlameDefDto flame = FindFlame(_previewFlameId);
                    if (flame != null && !data.OwnsFlame(flame.id))
                    {
                        if (_economyService != null && _economyService.TryPurchaseFlame(flame))
                        {
                            _progressionStore.SelectFlame(flame.id);
                            RevFlameRequested?.Invoke();
                            PurchaseSucceeded?.Invoke(flame.name);
                        }
                        else
                        {
                            PurchaseFailed?.Invoke("INSUFFICIENT FUNDS");
                        }
                        return true;
                    }
                    break;
                }
            }

            return false;
        }

        private void EquipPreviewedCosmeticIfOwned(PlayerSaveData data)
        {
            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                    if (data.OwnsPaint(_previewPaintId))
                    {
                        _progressionStore.SelectPaint(_previewPaintId);
                    }
                    break;
                case GarageCosmeticTab.Underglow:
                    if (data.OwnsUnderglow(_previewUnderglowId))
                    {
                        _progressionStore.SelectUnderglow(_previewUnderglowId);
                    }
                    break;
                case GarageCosmeticTab.Flames:
                    if (data.OwnsFlame(_previewFlameId))
                    {
                        _progressionStore.SelectFlame(_previewFlameId);
                        RevFlameRequested?.Invoke();
                    }
                    break;
            }
        }

        private bool TryGetUnownedActiveCosmeticLabel(PlayerSaveData data, out string label)
        {
            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                {
                    PaintDefDto paint = FindPaint(_previewPaintId);
                    if (paint != null && !data.OwnsPaint(paint.id))
                    {
                        label = FormatBuyLabel(paint.priceCash, paint.priceTokens, paint.isVipExclusive && !data.vipActive);
                        return true;
                    }
                    break;
                }
                case GarageCosmeticTab.Underglow:
                {
                    UnderglowDefDto glow = FindUnderglow(_previewUnderglowId);
                    if (glow != null && !data.OwnsUnderglow(glow.id))
                    {
                        label = FormatBuyLabel(glow.priceCash, glow.priceTokens, glow.isVipExclusive && !data.vipActive);
                        return true;
                    }
                    break;
                }
                case GarageCosmeticTab.Flames:
                {
                    NitroFlameDefDto flame = FindFlame(_previewFlameId);
                    if (flame != null && !data.OwnsFlame(flame.id))
                    {
                        label = FormatBuyLabel(flame.priceCash, flame.priceTokens, vipLocked: false);
                        return true;
                    }
                    break;
                }
            }

            label = string.Empty;
            return false;
        }

        private bool IsActiveCosmeticEquippable(PlayerSaveData data)
        {
            switch (_activeTab)
            {
                case GarageCosmeticTab.Paint:
                    return data.OwnsPaint(_previewPaintId)
                        && !string.Equals(data.selectedPaintId, _previewPaintId, StringComparison.Ordinal);
                case GarageCosmeticTab.Underglow:
                    return data.OwnsUnderglow(_previewUnderglowId)
                        && !string.Equals(data.selectedUnderglowId, _previewUnderglowId, StringComparison.Ordinal);
                case GarageCosmeticTab.Flames:
                    return data.OwnsFlame(_previewFlameId)
                        && !string.Equals(data.selectedFlameId, _previewFlameId, StringComparison.Ordinal);
                default:
                    return false;
            }
        }

        private VehicleDefDto FindVehicle(int id)
        {
            for (int i = 0; i < _vehicles.Count; i++)
            {
                if (_vehicles[i].id == id)
                {
                    return _vehicles[i];
                }
            }
            return null;
        }

        private PaintDefDto FindPaint(string id)
        {
            for (int i = 0; i < _paints.Count; i++)
            {
                if (string.Equals(_paints[i].id, id, StringComparison.Ordinal))
                {
                    return _paints[i];
                }
            }
            return null;
        }

        private UnderglowDefDto FindUnderglow(string id)
        {
            for (int i = 0; i < _underglows.Count; i++)
            {
                if (string.Equals(_underglows[i].id, id, StringComparison.Ordinal))
                {
                    return _underglows[i];
                }
            }
            return null;
        }

        private NitroFlameDefDto FindFlame(string id)
        {
            for (int i = 0; i < _flames.Count; i++)
            {
                if (string.Equals(_flames[i].id, id, StringComparison.Ordinal))
                {
                    return _flames[i];
                }
            }
            return null;
        }

        private static string FormatBuyLabel(int cash, int tokens, bool vipLocked)
        {
            if (vipLocked)
            {
                return "VIP ONLY";
            }
            if (tokens > 0)
            {
                return $"BUY {tokens} T";
            }
            if (cash > 0)
            {
                return $"BUY ${cash:N0}";
            }
            return "UNLOCK";
        }

        private static string FormatCosmeticStatus(bool owned, bool equipped, int cash, int tokens, bool isVipExclusive)
        {
            if (equipped) return "EQUIPPED";
            if (owned) return "OWNED";
            if (isVipExclusive) return "VIP EXCLUSIVE";
            if (tokens > 0) return $"{tokens} TOKENS";
            if (cash > 0) return $"${cash:N0}";
            return "INCLUDED";
        }

        private static Color UnpackSwatchColor(ulong hex, bool defaultToDark)
        {
            if (hex == 0ul)
            {
                return defaultToDark
                    ? new Color(0.08f, 0.10f, 0.14f, 1f)
                    : new Color(0.18f, 0.20f, 0.25f, 1f);
            }

            byte a = (byte)((hex >> 24) & 0xFFul);
            byte r = (byte)((hex >> 16) & 0xFFul);
            byte g = (byte)((hex >> 8) & 0xFFul);
            byte b = (byte)(hex & 0xFFul);
            if (a == 0)
            {
                a = 255;
            }

            return new Color32(r, g, b, a);
        }
    }
}
