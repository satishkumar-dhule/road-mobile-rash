using System;
using SignalTrap.Core;

namespace SignalTrap.Services
{
    /// <summary>
    /// Reactive wrapper around <see cref="SaveRepository"/> managing player selections,
    /// preferences, race result accumulation, atomic persistence, and change notifications.
    /// </summary>
    public sealed class ProgressionStore
    {
        private readonly SaveRepository _repository;
        private PlayerSaveData _data = new PlayerSaveData();

        /// <summary>Gets the active in-memory player save snapshot.</summary>
        public PlayerSaveData Data => _data;

        /// <summary>Raised whenever progression data is loaded or mutated.</summary>
        public event Action Changed;

        /// <summary>Creates a store backed by the default <see cref="SaveRepository"/> path.</summary>
        public ProgressionStore() : this(new SaveRepository())
        {
        }

        /// <summary>Creates a store backed by the supplied <see cref="SaveRepository"/>.</summary>
        /// <param name="repository">Persistence repository instance.</param>
        public ProgressionStore(SaveRepository repository)
        {
            _repository = repository ?? throw new ArgumentNullException(nameof(repository));
        }

        /// <summary>Loads player save data from disk and notifies subscribers.</summary>
        /// <returns>The loaded <see cref="PlayerSaveData"/> snapshot.</returns>
        public PlayerSaveData Load()
        {
            _data = _repository.Load() ?? new PlayerSaveData();
            Changed?.Invoke();
            return _data;
        }

        /// <summary>Persists the current <see cref="Data"/> snapshot atomically.</summary>
        /// <returns><c>true</c> if the save succeeded; otherwise <c>false</c>.</returns>
        public bool Save()
        {
            return _repository.Save(_data);
        }

        /// <summary>Selects an owned vehicle by ID, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="vehicleId">Vehicle identifier to equip.</param>
        public void SelectVehicle(int vehicleId)
        {
            if (vehicleId < 0 || !_data.OwnsVehicle(vehicleId) || _data.selectedVehicleId == vehicleId)
            {
                return;
            }

            _data.selectedVehicleId = vehicleId;
            CommitChanges();
        }

        /// <summary>Selects the active track index, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="trackIndex">Zero-based track index.</param>
        public void SelectTrack(int trackIndex)
        {
            int clamped = Math.Max(0, trackIndex);
            if (_data.selectedTrackIndex == clamped)
            {
                return;
            }

            _data.selectedTrackIndex = clamped;
            CommitChanges();
        }

        /// <summary>Selects an owned paint finish ID, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="paintId">Paint identifier to equip.</param>
        public void SelectPaint(string paintId)
        {
            if (string.IsNullOrEmpty(paintId)
                || !_data.OwnsPaint(paintId)
                || string.Equals(_data.selectedPaintId, paintId, StringComparison.Ordinal))
            {
                return;
            }

            _data.selectedPaintId = paintId;
            CommitChanges();
        }

        /// <summary>Selects an owned underglow ID, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="underglowId">Underglow identifier to equip.</param>
        public void SelectUnderglow(string underglowId)
        {
            if (string.IsNullOrEmpty(underglowId)
                || !_data.OwnsUnderglow(underglowId)
                || string.Equals(_data.selectedUnderglowId, underglowId, StringComparison.Ordinal))
            {
                return;
            }

            _data.selectedUnderglowId = underglowId;
            CommitChanges();
        }

        /// <summary>Selects an owned nitro flame ID, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="flameId">Nitro flame identifier to equip.</param>
        public void SelectFlame(string flameId)
        {
            if (string.IsNullOrEmpty(flameId)
                || !_data.OwnsFlame(flameId)
                || string.Equals(_data.selectedFlameId, flameId, StringComparison.Ordinal))
            {
                return;
            }

            _data.selectedFlameId = flameId;
            CommitChanges();
        }

        /// <summary>Enables or disables calm mode, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="enabled">Whether calm mode is enabled.</param>
        public void SetCalmMode(bool enabled)
        {
            if (_data.calmModeEnabled == enabled)
            {
                return;
            }

            _data.calmModeEnabled = enabled;
            CommitChanges();
        }

        /// <summary>Sets whether speed displays use metric units (km/h), persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="useMetric"><c>true</c> for km/h; <c>false</c> for mph.</param>
        public void SetUseMetric(bool useMetric)
        {
            if (_data.useMetricSpeed == useMetric)
            {
                return;
            }

            _data.useMetricSpeed = useMetric;
            CommitChanges();
        }

        /// <summary>Updates the preferred graphics quality tier, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="tier">Target quality tier.</param>
        public void SetQualityTier(QualityTier tier)
        {
            int tierValue = (int)tier;
            if (_data.preferredQualityTier == tierValue)
            {
                return;
            }

            _data.preferredQualityTier = tierValue;
            CommitChanges();
        }

        /// <summary>Updates the preferred camera preset, persists, and raises <see cref="Changed"/>.</summary>
        /// <param name="preset">Target camera preset.</param>
        public void SetCameraPreset(CameraPreset preset)
        {
            int presetValue = (int)preset;
            if (_data.preferredCameraPreset == presetValue)
            {
                return;
            }

            _data.preferredCameraPreset = presetValue;
            CommitChanges();
        }

        /// <summary>
        /// Applies completed race rewards and lifetime statistics, saves, and raises <see cref="Changed"/>.
        /// </summary>
        /// <param name="cashEarned">Cash payout earned in the run (negative values clamped to 0).</param>
        /// <param name="baitedCount">Number of blockers successfully baited (clamped to 0).</param>
        /// <param name="exitsCleared">Number of exits cleared cleanly (clamped to 0).</param>
        /// <param name="score">Final run score compared against <see cref="PlayerSaveData.bestScore"/>.</param>
        /// <param name="ratingDelta">Signed ranked rating adjustment (total rating clamped to at least 0).</param>
        public void RecordRaceResult(int cashEarned, int baitedCount, int exitsCleared, int score, int ratingDelta)
        {
            _data.cash = Math.Max(0, _data.cash + Math.Max(0, cashEarned));
            _data.totalBaitedCount += Math.Max(0, baitedCount);
            _data.totalExitsCleared += Math.Max(0, exitsCleared);
            if (score > _data.bestScore)
            {
                _data.bestScore = score;
            }
            _data.rankedRating = Math.Max(0, _data.rankedRating + ratingDelta);

            CommitChanges();
        }

        internal void CommitChanges()
        {
            Save();
            Changed?.Invoke();
        }
    }
}
