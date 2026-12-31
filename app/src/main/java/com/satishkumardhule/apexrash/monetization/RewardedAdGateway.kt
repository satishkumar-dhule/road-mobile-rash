package com.satishkumardhule.apexrash.monetization

sealed interface RewardedAdOutcome {
    data class RewardEarned(val placement: AdPlacement) : RewardedAdOutcome
    data class Unavailable(val placement: AdPlacement, val unitIdPlaceholder: String, val reason: String) : RewardedAdOutcome
    data class CapReached(val placement: AdPlacement) : RewardedAdOutcome
    data class Cooldown(val placement: AdPlacement, val secondsLeft: Long) : RewardedAdOutcome
}

interface RewardedAdGateway {
    fun requestRewardedAd(
        placement: AdPlacement,
        watchedToday: Int,
        lastWatchedEpochSec: Long,
        nowEpochSec: Long
    ): RewardedAdOutcome
}

/**
 * Mediation-ready rewarded ad gateway (AdMob / UMP consent ready).
 * Deliberately refuses to fake ad playback or grant unearned rewards until an ad SDK App ID
 * and live placement unit IDs are bound in AndroidManifest.xml and Play Console.
 */
class MediationRewardedAdGateway : RewardedAdGateway {
    override fun requestRewardedAd(
        placement: AdPlacement,
        watchedToday: Int,
        lastWatchedEpochSec: Long,
        nowEpochSec: Long
    ): RewardedAdOutcome {
        if (watchedToday >= MonetizationConfig.MAX_REWARDED_ADS_PER_DAY) {
            return RewardedAdOutcome.CapReached(placement)
        }
        val elapsed = nowEpochSec - lastWatchedEpochSec
        if (lastWatchedEpochSec > 0L && elapsed in 0 until MonetizationConfig.REWARDED_AD_COOLDOWN_SEC) {
            return RewardedAdOutcome.Cooldown(placement, MonetizationConfig.REWARDED_AD_COOLDOWN_SEC - elapsed)
        }
        val placeholder = MonetizationConfig.adUnitPlaceholders[placement] ?: "ADMOB_UNIT_UNSET"
        return RewardedAdOutcome.Unavailable(
            placement = placement,
            unitIdPlaceholder = placeholder,
            reason = "Rewarded video mediation is staged for release. Add your AdMob App ID and live unit ID ($placeholder) plus UMP consent before publishing."
        )
    }
}
