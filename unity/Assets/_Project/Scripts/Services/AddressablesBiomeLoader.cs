#nullable enable
using System;
using System.Collections.Generic;
using UnityEngine;
using UnityEngine.SceneManagement;
#if ADDRESSABLES_ENABLED
using UnityEngine.AddressableAssets;
using UnityEngine.ResourceManagement.AsyncOperations;
using UnityEngine.ResourceManagement.ResourceProviders;
#endif

namespace SignalTrap.Services
{
    public enum BiomeDeliveryTier
    {
        InstallTime,
        FastFollow,
        OnDemand
    }

    public enum BiomeDownloadState
    {
        NotDownloaded,
        Downloading,
        Ready,
        Error
    }

    [Serializable]
    public sealed class BiomePackStatus
    {
        public string biomeId = string.Empty;
        public string sceneAddress = string.Empty;
        public BiomeDeliveryTier deliveryTier = BiomeDeliveryTier.InstallTime;
        public BiomeDownloadState state = BiomeDownloadState.Ready;
        public long downloadBytes;
        public float progress;
        public string errorMessage = string.Empty;
    }

    /// <summary>
    /// Play Asset Delivery (PAD) biome streaming abstraction supporting install-time,
    /// fast-follow, and on-demand packs behind ADDRESSABLES_ENABLED.
    /// Falls back to direct Build Settings scene loading when Addressables are disabled.
    /// </summary>
    public sealed class AddressablesBiomeLoader
    {
        private readonly Dictionary<string, BiomePackStatus> _statuses = new Dictionary<string, BiomePackStatus>(8);

        public void RegisterPack(string biomeId, string sceneAddress, BiomeDeliveryTier tier, long estimatedBytes = 0)
        {
            if (string.IsNullOrWhiteSpace(biomeId)) return;

            bool defaultReady = tier == BiomeDeliveryTier.InstallTime;
#if !ADDRESSABLES_ENABLED
            defaultReady = true;
#endif
            _statuses[biomeId] = new BiomePackStatus
            {
                biomeId = biomeId,
                sceneAddress = sceneAddress ?? string.Empty,
                deliveryTier = tier,
                state = defaultReady ? BiomeDownloadState.Ready : BiomeDownloadState.NotDownloaded,
                downloadBytes = estimatedBytes,
                progress = defaultReady ? 1f : 0f
            };
        }

        public BiomePackStatus GetStatus(string biomeId)
        {
            if (_statuses.TryGetValue(biomeId, out BiomePackStatus? status) && status != null)
            {
                return status;
            }

            return new BiomePackStatus
            {
                biomeId = biomeId,
                sceneAddress = biomeId,
                deliveryTier = BiomeDeliveryTier.InstallTime,
                state = BiomeDownloadState.Ready,
                progress = 1f
            };
        }

        public void QueryDownloadSize(string biomeId, Action<long> onComplete)
        {
            BiomePackStatus status = GetStatus(biomeId);
#if ADDRESSABLES_ENABLED
            AsyncOperationHandle<long> sizeHandle = Addressables.GetDownloadSizeAsync(status.sceneAddress);
            sizeHandle.Completed += handle =>
            {
                if (handle.Status == AsyncOperationStatus.Succeeded)
                {
                    status.downloadBytes = handle.Result;
                    if (handle.Result == 0)
                    {
                        status.state = BiomeDownloadState.Ready;
                        status.progress = 1f;
                    }
                    onComplete?.Invoke(handle.Result);
                }
                else
                {
                    status.state = BiomeDownloadState.Error;
                    status.errorMessage = handle.OperationException?.Message ?? "Size query failed";
                    onComplete?.Invoke(status.downloadBytes);
                }
                Addressables.Release(handle);
            };
#else
            onComplete?.Invoke(0L);
#endif
        }

        public void DownloadPack(
            string biomeId,
            Action<float>? onProgress = null,
            Action<bool, string>? onComplete = null)
        {
            BiomePackStatus status = GetStatus(biomeId);
            if (status.state == BiomeDownloadState.Ready)
            {
                onProgress?.Invoke(1f);
                onComplete?.Invoke(true, string.Empty);
                return;
            }

#if ADDRESSABLES_ENABLED
            status.state = BiomeDownloadState.Downloading;
            status.progress = 0f;
            AsyncOperationHandle downloadHandle = Addressables.DownloadDependenciesAsync(status.sceneAddress);

            // Caller may also poll GetStatus(biomeId).progress per frame while active.
            downloadHandle.Completed += handle =>
            {
                if (handle.Status == AsyncOperationStatus.Succeeded)
                {
                    status.state = BiomeDownloadState.Ready;
                    status.progress = 1f;
                    onProgress?.Invoke(1f);
                    onComplete?.Invoke(true, string.Empty);
                }
                else
                {
                    status.state = BiomeDownloadState.Error;
                    status.errorMessage = handle.OperationException?.Message ?? "Download failed";
                    onComplete?.Invoke(false, status.errorMessage);
                }
                Addressables.Release(handle);
            };
#else
            status.state = BiomeDownloadState.Ready;
            status.progress = 1f;
            onProgress?.Invoke(1f);
            onComplete?.Invoke(true, string.Empty);
#endif
        }

        public void LoadBiomeScene(
            string biomeId,
            LoadSceneMode mode = LoadSceneMode.Single,
            Action<bool>? onComplete = null)
        {
            BiomePackStatus status = GetStatus(biomeId);

#if ADDRESSABLES_ENABLED
            AsyncOperationHandle<SceneInstance> loadHandle = Addressables.LoadSceneAsync(status.sceneAddress, mode);
            loadHandle.Completed += handle =>
            {
                bool ok = handle.Status == AsyncOperationStatus.Succeeded;
                if (!ok)
                {
                    Debug.LogError($"[AddressablesBiomeLoader] Failed loading scene '{status.sceneAddress}': {handle.OperationException?.Message}");
                }
                onComplete?.Invoke(ok);
            };
#else
            AsyncOperation? op = SceneManager.LoadSceneAsync(status.sceneAddress, mode);
            if (op == null)
            {
                Debug.LogError($"[AddressablesBiomeLoader] Scene '{status.sceneAddress}' is not in Build Settings.");
                onComplete?.Invoke(false);
                return;
            }
            op.completed += _ => onComplete?.Invoke(true);
#endif
        }
    }
}
