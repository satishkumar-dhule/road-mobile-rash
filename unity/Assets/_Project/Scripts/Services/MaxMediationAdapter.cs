using System;
using System.Collections.Generic;
using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Services
{
    /// <summary>
    /// AppLovin MAX rewarded-ad mediation adapter implementing <see cref="IRewardedOfferPort"/>.
    /// Gated behind <c>APPLOVIN_MAX_ENABLED</c>; enforces per-placement cooldowns and delegates
    /// local grants to <see cref="LocalRewardedOfferPort"/> when the MAX SDK is absent.
    /// </summary>
    public sealed class MaxMediationAdapter : IRewardedOfferPort
    {
        /// <summary>Minimum elapsed seconds required between claims for the same placement.</summary>
        public const float CooldownSeconds = 30f;

        private readonly LocalRewardedOfferPort _fallback = new LocalRewardedOfferPort();
        private readonly Dictionary<RewardedPlacement, float> _lastClaimTimes = new Dictionary<RewardedPlacement, float>();
        private readonly string _rewardedAdUnitId;
        private readonly Func<float> _clockSeconds;

#if APPLOVIN_MAX_ENABLED
        private Action<bool> _pendingReadyCallback;
        private Action<bool> _pendingShowCallback;
        private RewardedPlacement _pendingPlacement;
        private bool _rewardEarnedForPendingShow;
        private bool _callbacksRegistered;
#endif

        /// <summary>Gets whether the mediation adapter has completed initialization.</summary>
        public bool IsInitialized { get; private set; }

        /// <summary>Gets the configured AppLovin MAX rewarded ad unit ID.</summary>
        public string RewardedAdUnitId => _rewardedAdUnitId;

        /// <summary>
        /// Creates a new <see cref="MaxMediationAdapter"/> instance.
        /// </summary>
        /// <param name="rewardedAdUnitId">Optional AppLovin MAX rewarded ad unit identifier.</param>
        /// <param name="clockSeconds">Optional monotonic clock delegate returning seconds (defaults to <c>Time.realtimeSinceStartup</c>).</param>
        public MaxMediationAdapter(string rewardedAdUnitId = "", Func<float> clockSeconds = null)
        {
            _rewardedAdUnitId = rewardedAdUnitId ?? string.Empty;
            _clockSeconds = clockSeconds ?? DefaultClock;
        }

        /// <summary>
        /// Initializes mediation callbacks and preloads rewarded inventory when enabled.
        /// </summary>
        /// <param name="onReady">Optional completion callback receiving initialization success.</param>
        public void Initialize(Action<bool> onReady = null)
        {
#if APPLOVIN_MAX_ENABLED
            if (string.IsNullOrEmpty(_rewardedAdUnitId))
            {
                Debug.LogWarning("[MaxMediationAdapter] Rewarded ad unit ID is empty; MAX initialization skipped.");
                IsInitialized = false;
                onReady?.Invoke(false);
                return;
            }

            _pendingReadyCallback = onReady;
            if (!_callbacksRegistered)
            {
                MaxSdkCallbacks.OnSdkInitializedEvent += HandleSdkInitialized;
                MaxSdkCallbacks.Rewarded.OnAdReceivedRewardEvent += HandleRewardedReceivedReward;
                MaxSdkCallbacks.Rewarded.OnAdHiddenEvent += HandleRewardedHidden;
                MaxSdkCallbacks.Rewarded.OnAdDisplayFailedEvent += HandleRewardedDisplayFailed;
                MaxSdkCallbacks.Rewarded.OnAdLoadFailedEvent += HandleRewardedLoadFailed;
                _callbacksRegistered = true;
            }

            MaxSdk.InitializeSdk();
#else
            IsInitialized = true;
            onReady?.Invoke(true);
#endif
        }

        /// <summary>
        /// Returns the remaining cooldown time in seconds before <paramref name="placement"/> can be claimed again.
        /// </summary>
        /// <param name="placement">Rewarded placement identifier.</param>
        /// <returns>Seconds remaining, clamped to zero when ready.</returns>
        public float GetRemainingCooldown(RewardedPlacement placement)
        {
            if (!_lastClaimTimes.TryGetValue(placement, out float lastClaimTime))
            {
                return 0f;
            }

            float elapsed = Mathf.Max(0f, _clockSeconds() - lastClaimTime);
            return Mathf.Max(0f, CooldownSeconds - elapsed);
        }

        /// <summary>
        /// Checks whether <paramref name="placement"/> is off cooldown and eligible to be claimed.
        /// </summary>
        /// <param name="placement">Rewarded placement identifier.</param>
        /// <returns><c>true</c> if the placement can be claimed now; otherwise <c>false</c>.</returns>
        public bool CanClaim(RewardedPlacement placement)
        {
            if (GetRemainingCooldown(placement) > 0f)
            {
                return false;
            }

#if APPLOVIN_MAX_ENABLED
            if (!IsInitialized || string.IsNullOrEmpty(_rewardedAdUnitId))
            {
                return false;
            }

            return MaxSdk.IsRewardedAdReady(_rewardedAdUnitId);
#else
            return _fallback.CanClaim(placement);
#endif
        }

        /// <summary>
        /// Records a cooldown claim timestamp and grants the rewarded offer through the fallback port.
        /// </summary>
        /// <param name="placement">Rewarded placement identifier.</param>
        /// <returns><c>true</c> if the reward was granted; otherwise <c>false</c>.</returns>
        public bool GrantOffer(RewardedPlacement placement)
        {
            if (GetRemainingCooldown(placement) > 0f)
            {
                return false;
            }

            if (!_fallback.GrantOffer(placement))
            {
                return false;
            }

            _lastClaimTimes[placement] = _clockSeconds();
            return true;
        }

        /// <summary>
        /// Presents a rewarded ad placement and invokes <paramref name="onComplete"/> with whether the reward was earned.
        /// </summary>
        /// <param name="placement">Rewarded placement identifier.</param>
        /// <param name="onComplete">Callback invoked when presentation finishes or cannot start.</param>
        public void ShowRewarded(RewardedPlacement placement, Action<bool> onComplete)
        {
            if (!CanClaim(placement))
            {
                onComplete?.Invoke(false);
                return;
            }

#if APPLOVIN_MAX_ENABLED
            _pendingPlacement = placement;
            _pendingShowCallback = onComplete;
            _rewardEarnedForPendingShow = false;
            MaxSdk.ShowRewardedAd(_rewardedAdUnitId);
#else
            bool granted = GrantOffer(placement);
            onComplete?.Invoke(granted);
#endif
        }

        private static float DefaultClock()
        {
            return Time.realtimeSinceStartup;
        }

#if APPLOVIN_MAX_ENABLED
        private void HandleSdkInitialized(MaxSdkBase.SdkConfiguration configuration)
        {
            IsInitialized = true;
            MaxSdk.LoadRewardedAd(_rewardedAdUnitId);

            Action<bool> cb = _pendingReadyCallback;
            _pendingReadyCallback = null;
            cb?.Invoke(true);
        }

        private void HandleRewardedReceivedReward(string adUnitId, MaxSdk.Reward reward, MaxSdkBase.AdInfo adInfo)
        {
            if (!string.Equals(adUnitId, _rewardedAdUnitId, StringComparison.Ordinal)) return;
            _rewardEarnedForPendingShow = true;
        }

        private void HandleRewardedHidden(string adUnitId, MaxSdkBase.AdInfo adInfo)
        {
            if (!string.Equals(adUnitId, _rewardedAdUnitId, StringComparison.Ordinal)) return;

            bool granted = _rewardEarnedForPendingShow && GrantOffer(_pendingPlacement);
            _rewardEarnedForPendingShow = false;

            Action<bool> cb = _pendingShowCallback;
            _pendingShowCallback = null;
            MaxSdk.LoadRewardedAd(_rewardedAdUnitId);
            cb?.Invoke(granted);
        }

        private void HandleRewardedDisplayFailed(string adUnitId, MaxSdkBase.ErrorInfo errorInfo, MaxSdkBase.AdInfo adInfo)
        {
            if (!string.Equals(adUnitId, _rewardedAdUnitId, StringComparison.Ordinal)) return;
            Debug.LogWarning($"[MaxMediationAdapter] Rewarded ad failed to display: {errorInfo.Message}");

            _rewardEarnedForPendingShow = false;
            Action<bool> cb = _pendingShowCallback;
            _pendingShowCallback = null;
            MaxSdk.LoadRewardedAd(_rewardedAdUnitId);
            cb?.Invoke(false);
        }

        private void HandleRewardedLoadFailed(string adUnitId, MaxSdkBase.ErrorInfo errorInfo)
        {
            if (!string.Equals(adUnitId, _rewardedAdUnitId, StringComparison.Ordinal)) return;
            Debug.LogWarning($"[MaxMediationAdapter] Rewarded ad failed to load: {errorInfo.Message}");
        }
#endif
    }
}
