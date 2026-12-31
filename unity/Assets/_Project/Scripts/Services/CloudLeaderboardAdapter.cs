#nullable enable
using System;
using System.Text;
using UnityEngine;
#if GPGS_ENABLED && UNITY_ANDROID
using GooglePlayGames;
using GooglePlayGames.BasicApi;
using GooglePlayGames.BasicApi.SavedGame;
#endif

namespace SignalTrap.Services
{
    public interface ICloudLeaderboardPort
    {
        bool IsAuthenticated { get; }
        void SignIn(Action<bool>? onComplete = null);
        void SubmitScore(string leaderboardId, long score, Action<bool>? onComplete = null);
        void ShowLeaderboard(string leaderboardId);
        void SaveCloudSnapshot(string slotName, string jsonPayload, Action<bool>? onComplete = null);
        void LoadCloudSnapshot(string slotName, Action<string?> onComplete);
    }

    /// <summary>
    /// Google Play Games Services v2 adapter (leaderboards & cloud saved games) behind GPGS_ENABLED.
    /// Falls back to in-memory local tracking when GPGS SDK is not installed.
    /// </summary>
    public sealed class CloudLeaderboardAdapter : ICloudLeaderboardPort
    {
        private string? _localCachedSlotName;
        private string? _localCachedJson;

        public bool IsAuthenticated { get; private set; }

        public void SignIn(Action<bool>? onComplete = null)
        {
#if GPGS_ENABLED && UNITY_ANDROID
            PlayGamesPlatform.Activate();
            PlayGamesPlatform.Instance.Authenticate(status =>
            {
                IsAuthenticated = status == SignInStatus.Success;
                onComplete?.Invoke(IsAuthenticated);
            });
#else
            IsAuthenticated = false;
            onComplete?.Invoke(false);
#endif
        }

        public void SubmitScore(string leaderboardId, long score, Action<bool>? onComplete = null)
        {
            if (string.IsNullOrWhiteSpace(leaderboardId))
            {
                onComplete?.Invoke(false);
                return;
            }

#if GPGS_ENABLED && UNITY_ANDROID
            if (IsAuthenticated)
            {
                Social.ReportScore(score, leaderboardId, success => onComplete?.Invoke(success));
                return;
            }
#endif
            Debug.Log($"[CloudLeaderboardLocal] Score {score} recorded for '{leaderboardId}' (offline).");
            onComplete?.Invoke(false);
        }

        public void ShowLeaderboard(string leaderboardId)
        {
#if GPGS_ENABLED && UNITY_ANDROID
            if (IsAuthenticated)
            {
                PlayGamesPlatform.Instance.ShowLeaderboardUI(leaderboardId);
                return;
            }
#endif
            Debug.Log($"[CloudLeaderboardLocal] Leaderboard UI requested for '{leaderboardId}' (GPGS inactive).");
        }

        public void SaveCloudSnapshot(string slotName, string jsonPayload, Action<bool>? onComplete = null)
        {
            if (string.IsNullOrWhiteSpace(slotName))
            {
                onComplete?.Invoke(false);
                return;
            }

#if GPGS_ENABLED && UNITY_ANDROID
            if (IsAuthenticated)
            {
                ISavedGameClient savedGameClient = PlayGamesPlatform.Instance.SavedGame;
                savedGameClient.OpenWithAutomaticConflictResolution(
                    slotName,
                    DataSource.ReadCacheOrNetwork,
                    ConflictResolutionStrategy.UseLongestPlaytime,
                    (status, metadata) =>
                    {
                        if (status != SavedGameRequestStatus.Success)
                        {
                            onComplete?.Invoke(false);
                            return;
                        }

                        byte[] bytes = Encoding.UTF8.GetBytes(jsonPayload ?? string.Empty);
                        var update = new SavedGameMetadataUpdate.Builder()
                            .WithUpdatedDescription($"SignalTrap save {DateTime.UtcNow:O}")
                            .Build();
                        savedGameClient.CommitUpdate(metadata, update, bytes, (writeStatus, _) =>
                        {
                            onComplete?.Invoke(writeStatus == SavedGameRequestStatus.Success);
                        });
                    });
                return;
            }
#endif
            _localCachedSlotName = slotName;
            _localCachedJson = jsonPayload;
            onComplete?.Invoke(false);
        }

        public void LoadCloudSnapshot(string slotName, Action<string?> onComplete)
        {
            if (onComplete == null) return;

#if GPGS_ENABLED && UNITY_ANDROID
            if (IsAuthenticated && !string.IsNullOrWhiteSpace(slotName))
            {
                ISavedGameClient savedGameClient = PlayGamesPlatform.Instance.SavedGame;
                savedGameClient.OpenWithAutomaticConflictResolution(
                    slotName,
                    DataSource.ReadCacheOrNetwork,
                    ConflictResolutionStrategy.UseLongestPlaytime,
                    (status, metadata) =>
                    {
                        if (status != SavedGameRequestStatus.Success)
                        {
                            onComplete(null);
                            return;
                        }

                        savedGameClient.ReadBinaryData(metadata, (readStatus, data) =>
                        {
                            if (readStatus != SavedGameRequestStatus.Success || data == null || data.Length == 0)
                            {
                                onComplete(null);
                                return;
                            }
                            onComplete(Encoding.UTF8.GetString(data));
                        });
                    });
                return;
            }
#endif
            onComplete(string.Equals(_localCachedSlotName, slotName, StringComparison.Ordinal) ? _localCachedJson : null);
        }
    }
}
