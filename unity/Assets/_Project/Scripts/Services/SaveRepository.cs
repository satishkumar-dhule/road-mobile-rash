#nullable enable
using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Services
{
    [Serializable]
    public sealed class PlayerSaveData
    {
        public int schemaVersion = SaveRepository.CurrentSchemaVersion;
        public long updatedAtUnixMs;
        public int cash = 1500;
        public int tokens = 10;
        public int rankedRating;
        public int selectedVehicleId;
        public int selectedTrackIndex;
        public string selectedPaintId = "stock";
        public string selectedUnderglowId = "none";
        public string selectedFlameId = "stock";
        public bool calmModeEnabled;
        public bool useMetricSpeed = true;
        public int preferredQualityTier = (int)QualityTier.Balanced;
        public int preferredCameraPreset = (int)CameraPreset.LiveCam;
        public int[] ownedVehicleIds = { 0 };
        public string[] ownedPaintIds = { "stock" };
        public string[] ownedUnderglowIds = { "none" };
        public string[] ownedFlameIds = { "stock" };
        public bool vipActive;
        public bool roadPassVipActive;
        public int bestScore;
        public int totalBaitedCount;
        public int totalExitsCleared;

        public bool OwnsVehicle(int vehicleId) => ContainsInt(ownedVehicleIds, vehicleId);
        public bool OwnsPaint(string paintId) => ContainsString(ownedPaintIds, paintId);
        public bool OwnsUnderglow(string underglowId) => ContainsString(ownedUnderglowIds, underglowId);
        public bool OwnsFlame(string flameId) => ContainsString(ownedFlameIds, flameId);

        public void GrantVehicle(int vehicleId) => ownedVehicleIds = AppendUniqueInt(ownedVehicleIds, vehicleId);
        public void GrantPaint(string paintId) => ownedPaintIds = AppendUniqueString(ownedPaintIds, paintId);
        public void GrantUnderglow(string underglowId) => ownedUnderglowIds = AppendUniqueString(ownedUnderglowIds, underglowId);
        public void GrantFlame(string flameId) => ownedFlameIds = AppendUniqueString(ownedFlameIds, flameId);

        private static bool ContainsInt(int[]? values, int target)
        {
            if (values == null) return false;
            for (int i = 0; i < values.Length; i++)
            {
                if (values[i] == target) return true;
            }
            return false;
        }

        private static bool ContainsString(string[]? values, string target)
        {
            if (values == null || string.IsNullOrEmpty(target)) return false;
            for (int i = 0; i < values.Length; i++)
            {
                if (string.Equals(values[i], target, StringComparison.Ordinal)) return true;
            }
            return false;
        }

        private static int[] AppendUniqueInt(int[]? values, int item)
        {
            if (ContainsInt(values, item)) return values ?? new[] { item };
            var list = values != null ? new List<int>(values) : new List<int>();
            list.Add(item);
            return list.ToArray();
        }

        private static string[] AppendUniqueString(string[]? values, string item)
        {
            if (string.IsNullOrEmpty(item) || ContainsString(values, item))
            {
                return values ?? Array.Empty<string>();
            }
            var list = values != null ? new List<string>(values) : new List<string>();
            list.Add(item);
            return list.ToArray();
        }
    }

    /// <summary>
    /// Atomic JSON save repository stored under Application.persistentDataPath
    /// with rotating .bak backup recovery and forward schema migration.
    /// </summary>
    public sealed class SaveRepository
    {
        public const int CurrentSchemaVersion = 2;
        public const string DefaultFileName = "signal_trap_save.json";

        private readonly string _savePath;
        private readonly string _backupPath;
        private readonly string _tempPath;

        public string SavePath => _savePath;
        public string BackupPath => _backupPath;

        public SaveRepository(string? customDirectory = null, string fileName = DefaultFileName)
        {
            string dir = string.IsNullOrWhiteSpace(customDirectory)
                ? Application.persistentDataPath
                : customDirectory!;
            _savePath = Path.Combine(dir, fileName);
            _backupPath = _savePath + ".bak";
            _tempPath = _savePath + ".tmp";
        }

        public PlayerSaveData Load()
        {
            if (TryReadFile(_savePath, out PlayerSaveData primary))
            {
                return MigrateIfNeeded(primary);
            }

            if (TryReadFile(_backupPath, out PlayerSaveData backup))
            {
                Debug.LogWarning("[SaveRepository] Primary save unreadable; recovered from .bak backup.");
                PlayerSaveData migrated = MigrateIfNeeded(backup);
                Save(migrated);
                return migrated;
            }

            return new PlayerSaveData();
        }

        public bool Save(PlayerSaveData data)
        {
            if (data == null) throw new ArgumentNullException(nameof(data));

            try
            {
                string? directory = Path.GetDirectoryName(_savePath);
                if (!string.IsNullOrEmpty(directory) && !Directory.Exists(directory!))
                {
                    Directory.CreateDirectory(directory!);
                }

                data.schemaVersion = CurrentSchemaVersion;
                data.updatedAtUnixMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();

                string json = JsonUtility.ToJson(data, prettyPrint: true);
                byte[] bytes = Encoding.UTF8.GetBytes(json);

                using (var stream = new FileStream(_tempPath, FileMode.Create, FileAccess.Write, FileShare.None))
                {
                    stream.Write(bytes, 0, bytes.Length);
                    stream.Flush(flushToDisk: true);
                }

                if (File.Exists(_savePath))
                {
                    File.Replace(_tempPath, _savePath, _backupPath, ignoreMetadataErrors: true);
                }
                else
                {
                    File.Move(_tempPath, _savePath);
                }

                return true;
            }
            catch (Exception ex)
            {
                Debug.LogError($"[SaveRepository] Failed atomic save to '{_savePath}': {ex.Message}");
                TryDeleteTemp();
                return false;
            }
        }

        public void DeleteAll()
        {
            TryDelete(_savePath);
            TryDelete(_backupPath);
            TryDelete(_tempPath);
        }

        private static bool TryReadFile(string path, out PlayerSaveData data)
        {
            data = new PlayerSaveData();
            if (!File.Exists(path)) return false;

            try
            {
                string json = File.ReadAllText(path, Encoding.UTF8);
                if (string.IsNullOrWhiteSpace(json)) return false;

                PlayerSaveData? parsed = JsonUtility.FromJson<PlayerSaveData>(json);
                if (parsed == null) return false;

                data = parsed;
                return true;
            }
            catch (Exception ex)
            {
                Debug.LogWarning($"[SaveRepository] Failed reading '{path}': {ex.Message}");
                return false;
            }
        }

        private static PlayerSaveData MigrateIfNeeded(PlayerSaveData data)
        {
            if (data.schemaVersion < 1)
            {
                data.ownedVehicleIds = data.ownedVehicleIds == null || data.ownedVehicleIds.Length == 0
                    ? new[] { 0 }
                    : data.ownedVehicleIds;
                data.selectedPaintId = string.IsNullOrEmpty(data.selectedPaintId) ? "stock" : data.selectedPaintId;
                data.ownedPaintIds = data.ownedPaintIds == null || data.ownedPaintIds.Length == 0
                    ? new[] { "stock" }
                    : data.ownedPaintIds;
                data.schemaVersion = 1;
            }

            if (data.schemaVersion < 2)
            {
                data.selectedUnderglowId = string.IsNullOrEmpty(data.selectedUnderglowId) ? "none" : data.selectedUnderglowId;
                data.selectedFlameId = string.IsNullOrEmpty(data.selectedFlameId) ? "stock" : data.selectedFlameId;
                data.ownedUnderglowIds = data.ownedUnderglowIds == null || data.ownedUnderglowIds.Length == 0
                    ? new[] { "none" }
                    : data.ownedUnderglowIds;
                data.ownedFlameIds = data.ownedFlameIds == null || data.ownedFlameIds.Length == 0
                    ? new[] { "stock" }
                    : data.ownedFlameIds;
                if (data.preferredQualityTier < 0 || data.preferredQualityTier > 2)
                {
                    data.preferredQualityTier = (int)QualityTier.Balanced;
                }
                if (data.preferredCameraPreset < 0 || data.preferredCameraPreset > 3)
                {
                    data.preferredCameraPreset = (int)CameraPreset.LiveCam;
                }
                data.schemaVersion = CurrentSchemaVersion;
            }

            return data;
        }

        private void TryDeleteTemp() => TryDelete(_tempPath);

        private static void TryDelete(string path)
        {
            try
            {
                if (File.Exists(path)) File.Delete(path);
            }
            catch
            {
                // Ignore cleanup failure on locked files.
            }
        }
    }
}
