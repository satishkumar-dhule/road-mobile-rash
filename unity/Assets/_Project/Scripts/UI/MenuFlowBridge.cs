using System;
using SignalTrap.Core;
using SignalTrap.Gameplay;
using SignalTrap.Gameplay.DataDefs;
using SignalTrap.Services;
using UnityEngine;

namespace SignalTrap.UI
{
    /// <summary>
    /// Thin Wave 2 integration bridge connecting <see cref="GameFlowController"/>,
    /// <see cref="GarageTurntableController"/>, and persistent services to
    /// <see cref="MainMenuController"/> and <see cref="GarageShowroomController"/>.
    /// Safe to attach in Boot/Menu, GarageShowroom, or combined scenes.
    /// </summary>
    public sealed class MenuFlowBridge : MonoBehaviour
    {
        [Header("Flow & Showroom References (auto-resolved once if empty)")]
        [SerializeField] private GameFlowController gameFlow;
        [SerializeField] private MainMenuController mainMenu;
        [SerializeField] private GarageShowroomController garageShowroom;
        [SerializeField] private GarageTurntableController garageTurntable;

        private bool _subscribed;
        private string _selectedBiomeId = string.Empty;

        private void Awake()
        {
            ResolveReferences();
        }

        private void OnEnable()
        {
            ResolveReferences();
            Subscribe();
            BindAllViews();
        }

        private void OnDisable()
        {
            Unsubscribe();
        }

        /// <summary>Explicitly binds flow and menu/garage controllers and re-syncs UI state.</summary>
        public void Bind(
            GameFlowController flow,
            MainMenuController menu = null,
            GarageShowroomController showroom = null,
            GarageTurntableController turntable = null)
        {
            Unsubscribe();

            gameFlow = flow;
            mainMenu = menu;
            garageShowroom = showroom;
            garageTurntable = turntable;

            ResolveReferences();
            Subscribe();
            BindAllViews();
        }

        private void ResolveReferences()
        {
            if (gameFlow == null)
            {
                gameFlow = GameFlowController.Instance ?? FindFirstObjectByType<GameFlowController>();
            }
            if (mainMenu == null)
            {
                mainMenu = GetComponent<MainMenuController>() ?? FindFirstObjectByType<MainMenuController>();
            }
            if (garageShowroom == null)
            {
                garageShowroom = GetComponent<GarageShowroomController>() ?? FindFirstObjectByType<GarageShowroomController>();
            }
            if (garageTurntable == null)
            {
                garageTurntable = FindFirstObjectByType<GarageTurntableController>();
            }
        }

        private void Subscribe()
        {
            if (_subscribed) return;
            _subscribed = true;

            if (gameFlow != null)
            {
                gameFlow.ServicesReady += BindAllViews;
            }

            if (mainMenu != null)
            {
                mainMenu.PlayRequested += HandlePlayRequested;
                mainMenu.GarageRequested += HandleGarageRequested;
                mainMenu.SelectBiomeRequested += HandleSelectBiomeRequested;
                mainMenu.CycleQualityRequested += HandleCycleQualityRequested;
                mainMenu.DownloadBiomeRequested += HandleDownloadBiomeRequested;
                mainMenu.SettingsChanged += HandleSettingsChanged;
            }

            if (garageShowroom != null)
            {
                garageShowroom.BackRequested += HandleGarageBackRequested;
                garageShowroom.RaceRequested += HandlePlayRequested;
                garageShowroom.VehiclePreviewChanged += HandleVehiclePreviewChanged;
                garageShowroom.PaintPreviewChanged += HandlePaintPreviewChanged;
                garageShowroom.UnderglowPreviewChanged += HandleUnderglowPreviewChanged;
                garageShowroom.FlamePreviewChanged += HandleFlamePreviewChanged;
                garageShowroom.RevFlameRequested += HandleRevFlameRequested;
            }
        }

        private void Unsubscribe()
        {
            if (!_subscribed) return;
            _subscribed = false;

            if (gameFlow != null)
            {
                gameFlow.ServicesReady -= BindAllViews;
            }

            if (mainMenu != null)
            {
                mainMenu.PlayRequested -= HandlePlayRequested;
                mainMenu.GarageRequested -= HandleGarageRequested;
                mainMenu.SelectBiomeRequested -= HandleSelectBiomeRequested;
                mainMenu.CycleQualityRequested -= HandleCycleQualityRequested;
                mainMenu.DownloadBiomeRequested -= HandleDownloadBiomeRequested;
                mainMenu.SettingsChanged -= HandleSettingsChanged;
            }

            if (garageShowroom != null)
            {
                garageShowroom.BackRequested -= HandleGarageBackRequested;
                garageShowroom.RaceRequested -= HandlePlayRequested;
                garageShowroom.VehiclePreviewChanged -= HandleVehiclePreviewChanged;
                garageShowroom.PaintPreviewChanged -= HandlePaintPreviewChanged;
                garageShowroom.UnderglowPreviewChanged -= HandleUnderglowPreviewChanged;
                garageShowroom.FlamePreviewChanged -= HandleFlamePreviewChanged;
                garageShowroom.RevFlameRequested -= HandleRevFlameRequested;
            }
        }

        private void BindAllViews()
        {
            if (gameFlow == null) return;
            gameFlow.EnsureServicesInitialized();

            ProgressionStore store = gameFlow.ProgressionStore;
            PlayerSaveData save = store != null ? store.Data : null;

            BiomeTrackDef selectedTrack = FindSelectedTrack(save);
            if (selectedTrack != null && !string.IsNullOrEmpty(selectedTrack.heroBiomeId))
            {
                _selectedBiomeId = selectedTrack.heroBiomeId;
            }
            else if (string.IsNullOrEmpty(_selectedBiomeId) && gameFlow.Biomes != null && gameFlow.Biomes.Length > 0 && gameFlow.Biomes[0] != null)
            {
                _selectedBiomeId = gameFlow.Biomes[0].id;
            }

            if (mainMenu != null)
            {
                if (gameFlow.Biomes != null)
                {
                    mainMenu.BindBiomes(gameFlow.Biomes, gameFlow.BiomeLoader, _selectedBiomeId);
                }

                if (save != null)
                {
                    var settings = new MenuSettingsState(
                        (QualityTier)save.preferredQualityTier,
                        (CameraPreset)save.preferredCameraPreset,
                        save.calmModeEnabled,
                        save.useMetricSpeed);
                    mainMenu.SetState(settings);
                }
            }

            if (garageShowroom != null && gameFlow.Vehicles != null && gameFlow.EconomyCatalog != null)
            {
                garageShowroom.BindCatalog(
                    gameFlow.Vehicles,
                    gameFlow.EconomyCatalog,
                    gameFlow.EconomyService,
                    store);

                if (save != null && garageTurntable != null)
                {
                    VehicleDef activeVehicle = FindVehicleById(save.selectedVehicleId);
                    if (activeVehicle != null)
                    {
                        garageTurntable.PreviewVehicle(activeVehicle);
                    }
                }
            }
        }

        private void HandlePlayRequested()
        {
            if (gameFlow == null) return;
            BiomeTrackDef track = FindTrackByBiomeId(_selectedBiomeId)
                ?? FindSelectedTrack(gameFlow.ProgressionStore != null ? gameFlow.ProgressionStore.Data : null);
            gameFlow.StartRace(track, RashDifficulty.Street, true);
        }

        private void HandleGarageRequested()
        {
            gameFlow?.GoToGarage();
        }

        private void HandleGarageBackRequested()
        {
            gameFlow?.GoToMenu();
        }

        private void HandleSelectBiomeRequested(string biomeId)
        {
            _selectedBiomeId = biomeId ?? string.Empty;
            BiomeTrackDef match = FindTrackByBiomeId(_selectedBiomeId);
            if (match != null && gameFlow != null && gameFlow.ProgressionStore != null)
            {
                gameFlow.ProgressionStore.SelectTrack(match.index);
            }
        }

        private void HandleCycleQualityRequested(QualityTier tier)
        {
            gameFlow?.SetQualityTier(tier);
        }

        private void HandleDownloadBiomeRequested(string biomeId)
        {
            if (gameFlow == null || gameFlow.BiomeLoader == null || string.IsNullOrEmpty(biomeId))
            {
                return;
            }

            AddressablesBiomeLoader loader = gameFlow.BiomeLoader;
            loader.DownloadPack(
                biomeId,
                progress =>
                {
                    if (mainMenu != null)
                    {
                        BiomePackStatus st = loader.GetStatus(biomeId);
                        mainMenu.UpdateBiomeStatus(biomeId, BiomeDownloadState.Downloading, progress, st.downloadBytes);
                    }
                },
                (ok, _) =>
                {
                    if (mainMenu != null)
                    {
                        BiomePackStatus st = loader.GetStatus(biomeId);
                        mainMenu.UpdateBiomeStatus(
                            biomeId,
                            ok ? BiomeDownloadState.Ready : BiomeDownloadState.Error,
                            ok ? 1f : 0f,
                            st.downloadBytes);
                    }
                });
        }

        private void HandleSettingsChanged(MenuSettingsState settings)
        {
            if (gameFlow == null) return;
            gameFlow.SetQualityTier(settings.QualityTier);
            gameFlow.SetCameraPreset(settings.CameraPreset);
            gameFlow.SetCalmMode(settings.CalmMode);
            gameFlow.SetUseMetric(settings.UseMetricSpeed);
        }

        private void HandleVehiclePreviewChanged(VehicleDefDto dto)
        {
            if (garageTurntable == null || dto == null) return;
            VehicleDef def = FindVehicleById(dto.id);
            if (def != null)
            {
                garageTurntable.PreviewVehicle(def);
            }
        }

        private void HandlePaintPreviewChanged(PaintDefDto dto)
        {
            if (garageTurntable == null || dto == null) return;
            garageTurntable.PreviewPaint(dto);
        }

        private void HandleUnderglowPreviewChanged(UnderglowDefDto dto)
        {
            if (garageTurntable == null || dto == null) return;
            garageTurntable.PreviewUnderglow(dto);
        }

        private void HandleFlamePreviewChanged(NitroFlameDefDto dto)
        {
            if (garageTurntable == null || dto == null) return;
            garageTurntable.PreviewFlame(dto);
        }

        private void HandleRevFlameRequested()
        {
            garageTurntable?.TriggerRevFlame();
        }

        private BiomeTrackDef FindSelectedTrack(PlayerSaveData save)
        {
            if (gameFlow == null || gameFlow.Tracks == null || gameFlow.Tracks.Length == 0)
            {
                return null;
            }

            if (save != null)
            {
                for (int i = 0; i < gameFlow.Tracks.Length; i++)
                {
                    BiomeTrackDef track = gameFlow.Tracks[i];
                    if (track != null && track.index == save.selectedTrackIndex)
                    {
                        return track;
                    }
                }
            }

            return gameFlow.Tracks[0];
        }

        private BiomeTrackDef FindTrackByBiomeId(string biomeId)
        {
            if (gameFlow == null || gameFlow.Tracks == null || string.IsNullOrEmpty(biomeId))
            {
                return null;
            }

            for (int i = 0; i < gameFlow.Tracks.Length; i++)
            {
                BiomeTrackDef track = gameFlow.Tracks[i];
                if (track != null && string.Equals(track.heroBiomeId, biomeId, StringComparison.OrdinalIgnoreCase))
                {
                    return track;
                }
            }

            return null;
        }

        private VehicleDef FindVehicleById(int vehicleId)
        {
            if (gameFlow == null || gameFlow.Vehicles == null) return null;
            for (int i = 0; i < gameFlow.Vehicles.Length; i++)
            {
                VehicleDef def = gameFlow.Vehicles[i];
                if (def != null && def.id == vehicleId)
                {
                    return def;
                }
            }
            return null;
        }
    }
}
