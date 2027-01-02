package com.satishkumardhule.apexrash.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.satishkumardhule.apexrash.BuildConfig
import java.lang.ref.WeakReference

sealed interface RewardedAdOutcome {
    data class Loading(val placement: AdPlacement) : RewardedAdOutcome
    data class RewardEarned(val placement: AdPlacement) : RewardedAdOutcome
    data class Unavailable(val placement: AdPlacement, val unitIdPlaceholder: String, val reason: String) : RewardedAdOutcome
    data class CapReached(val placement: AdPlacement) : RewardedAdOutcome
    data class Cooldown(val placement: AdPlacement, val secondsLeft: Long) : RewardedAdOutcome
}

interface RewardedAdGateway {
    fun attachActivity(activity: Activity?)
    fun requestRewardedAd(
        placement: AdPlacement,
        watchedToday: Int,
        lastWatchedEpochSec: Long,
        nowEpochSec: Long,
        onOutcome: (RewardedAdOutcome) -> Unit = {}
    ): RewardedAdOutcome
}

/**
 * AdMob Rewarded Video gateway with strict daily frequency capping & cooldown.
 * - When [BuildConfig.ENABLE_LIVE_MONETIZATION] is false, never fakes ad playback or grants unearned rewards.
 * - When `true`, initializes MobileAds and loads/displays a live [RewardedAd] on the host [Activity].
 */
class MediationRewardedAdGateway(
    private val context: Context? = null
) : RewardedAdGateway {

    private var activityRef = WeakReference<Activity?>(null)
    private var sdkInitialized = false

    override fun attachActivity(activity: Activity?) {
        activityRef = WeakReference(activity)
    }

    override fun requestRewardedAd(
        placement: AdPlacement,
        watchedToday: Int,
        lastWatchedEpochSec: Long,
        nowEpochSec: Long,
        onOutcome: (RewardedAdOutcome) -> Unit
    ): RewardedAdOutcome {
        if (watchedToday >= MonetizationConfig.MAX_REWARDED_ADS_PER_DAY) {
            return RewardedAdOutcome.CapReached(placement).also(onOutcome)
        }
        val elapsed = nowEpochSec - lastWatchedEpochSec
        if (lastWatchedEpochSec > 0L && elapsed in 0 until MonetizationConfig.REWARDED_AD_COOLDOWN_SEC) {
            return RewardedAdOutcome.Cooldown(
                placement,
                MonetizationConfig.REWARDED_AD_COOLDOWN_SEC - elapsed
            ).also(onOutcome)
        }

        val unitId = MonetizationConfig.adUnitPlaceholders[placement] ?: "ADMOB_UNIT_UNSET"
        val hostActivity = activityRef.get()
        val appContext = context?.applicationContext ?: hostActivity?.applicationContext
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION || appContext == null || hostActivity == null) {
            return RewardedAdOutcome.Unavailable(
                placement = placement,
                unitIdPlaceholder = unitId,
                reason = "Rewarded video mediation is staged for release. Add your AdMob App ID and live unit ID ($unitId) plus UMP consent before publishing."
            ).also(onOutcome)
        }

        val activity = hostActivity
        if (!sdkInitialized) {
            sdkInitialized = true
            runCatching { MobileAds.initialize(appContext) }
        }

        val loading = RewardedAdOutcome.Loading(placement)
        onOutcome(loading)

        RewardedAd.load(
            activity,
            unitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    var earned = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            if (!earned) {
                                onOutcome(
                                    RewardedAdOutcome.Unavailable(
                                        placement = placement,
                                        unitIdPlaceholder = unitId,
                                        reason = "Clip closed early before reward was earned."
                                    )
                                )
                            }
                        }

                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            onOutcome(
                                RewardedAdOutcome.Unavailable(
                                    placement = placement,
                                    unitIdPlaceholder = unitId,
                                    reason = error.message
                                )
                            )
                        }
                    }
                    ad.show(activity) {
                        earned = true
                        onOutcome(RewardedAdOutcome.RewardEarned(placement))
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    onOutcome(
                        RewardedAdOutcome.Unavailable(
                            placement = placement,
                            unitIdPlaceholder = unitId,
                            reason = error.message
                        )
                    )
                }
            }
        )
        return loading
    }
}
