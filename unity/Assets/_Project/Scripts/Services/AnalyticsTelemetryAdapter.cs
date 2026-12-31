#nullable enable
using System;
using System.Collections.Generic;
using SignalTrap.Core;
using UnityEngine;
#if FIREBASE_ENABLED
using Firebase;
using Firebase.Analytics;
using Firebase.Crashlytics;
using Firebase.Extensions;
using Firebase.RemoteConfig;
#endif

namespace SignalTrap.Services
{
    public interface ITelemetryPort
    {
        bool IsInitialized { get; }
        void Initialize(Action<bool>? onReady = null);
        void LogEvent(string eventName, IReadOnlyDictionary<string, object>? parameters = null);
        void LogExitResult(MergeQuality quality, string exitName, int cashDelta);
        void LogRaceComplete(string biomeId, int cashEarned, int baitedCount, int exitsCleared, float avgFps);
        void RecordNonFatal(Exception exception, string context);
        string GetRemoteString(string key, string fallback);
        float GetRemoteFloat(string key, float fallback);
        bool GetRemoteBool(string key, bool fallback);
    }

    /// <summary>
    /// Firebase Analytics, Crashlytics, and Remote Config adapter gated behind FIREBASE_ENABLED.
    /// Compiles cleanly with structured local fallback logs when Firebase SDK is absent.
    /// </summary>
    public sealed class AnalyticsTelemetryAdapter : ITelemetryPort
    {
        public bool IsInitialized { get; private set; }

        public void Initialize(Action<bool>? onReady = null)
        {
#if FIREBASE_ENABLED
            FirebaseApp.CheckAndFixDependenciesAsync().ContinueWithOnMainThread(task =>
            {
                if (task.IsCompletedSuccessfully && task.Result == DependencyStatus.Available)
                {
                    Crashlytics.ReportUncaughtExceptionsAsFatal = true;
                    FirebaseRemoteConfig.DefaultInstance.FetchAndActivateAsync();
                    IsInitialized = true;
                    onReady?.Invoke(true);
                }
                else
                {
                    Debug.LogWarning($"[AnalyticsTelemetryAdapter] Firebase dependencies unavailable: {task.Result}");
                    IsInitialized = false;
                    onReady?.Invoke(false);
                }
            });
#else
            IsInitialized = true;
            onReady?.Invoke(true);
#endif
        }

        public void LogEvent(string eventName, IReadOnlyDictionary<string, object>? parameters = null)
        {
            if (string.IsNullOrWhiteSpace(eventName)) return;

#if FIREBASE_ENABLED
            if (!IsInitialized) return;
            if (parameters == null || parameters.Count == 0)
            {
                FirebaseAnalytics.LogEvent(eventName);
                return;
            }

            var fbParams = new List<Parameter>(parameters.Count);
            foreach (KeyValuePair<string, object> kvp in parameters)
            {
                switch (kvp.Value)
                {
                    case int i:
                        fbParams.Add(new Parameter(kvp.Key, i));
                        break;
                    case long l:
                        fbParams.Add(new Parameter(kvp.Key, l));
                        break;
                    case float f:
                        fbParams.Add(new Parameter(kvp.Key, f));
                        break;
                    case double d:
                        fbParams.Add(new Parameter(kvp.Key, d));
                        break;
                    case bool b:
                        fbParams.Add(new Parameter(kvp.Key, b ? 1L : 0L));
                        break;
                    default:
                        fbParams.Add(new Parameter(kvp.Key, kvp.Value?.ToString() ?? string.Empty));
                        break;
                }
            }
            FirebaseAnalytics.LogEvent(eventName, fbParams.ToArray());
#else
            Debug.Log($"[TelemetryLocal] {eventName}");
#endif
        }

        public void LogExitResult(MergeQuality quality, string exitName, int cashDelta)
        {
            LogEvent("exit_result", new Dictionary<string, object>
            {
                { "quality", quality.ToString() },
                { "exit_name", exitName ?? string.Empty },
                { "cash_delta", cashDelta }
            });
        }

        public void LogRaceComplete(string biomeId, int cashEarned, int baitedCount, int exitsCleared, float avgFps)
        {
            LogEvent("race_complete", new Dictionary<string, object>
            {
                { "biome_id", biomeId ?? string.Empty },
                { "cash_earned", cashEarned },
                { "baited_count", baitedCount },
                { "exits_cleared", exitsCleared },
                { "avg_fps", avgFps }
            });
        }

        public void RecordNonFatal(Exception exception, string context)
        {
            if (exception == null) return;
#if FIREBASE_ENABLED
            if (IsInitialized)
            {
                Crashlytics.SetCustomKey("last_context", context ?? string.Empty);
                Crashlytics.LogException(exception);
                return;
            }
#endif
            Debug.LogWarning($"[TelemetryLocal] NonFatal ({context}): {exception.Message}");
        }

        public string GetRemoteString(string key, string fallback)
        {
#if FIREBASE_ENABLED
            if (IsInitialized && !string.IsNullOrEmpty(key))
            {
                ConfigValue val = FirebaseRemoteConfig.DefaultInstance.GetValue(key);
                if (val.Source != ValueSource.StaticValue) return val.StringValue;
            }
#endif
            return fallback;
        }

        public float GetRemoteFloat(string key, float fallback)
        {
#if FIREBASE_ENABLED
            if (IsInitialized && !string.IsNullOrEmpty(key))
            {
                ConfigValue val = FirebaseRemoteConfig.DefaultInstance.GetValue(key);
                if (val.Source != ValueSource.StaticValue) return (float)val.DoubleValue;
            }
#endif
            return fallback;
        }

        public bool GetRemoteBool(string key, bool fallback)
        {
#if FIREBASE_ENABLED
            if (IsInitialized && !string.IsNullOrEmpty(key))
            {
                ConfigValue val = FirebaseRemoteConfig.DefaultInstance.GetValue(key);
                if (val.Source != ValueSource.StaticValue) return val.BooleanValue;
            }
#endif
            return fallback;
        }
    }
}
