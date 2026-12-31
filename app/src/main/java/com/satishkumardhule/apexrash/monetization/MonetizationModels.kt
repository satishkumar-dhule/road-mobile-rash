package com.satishkumardhule.apexrash.monetization

import androidx.compose.runtime.Immutable

enum class StoreProductType {
    INAPP,
    SUBS
}

enum class StoreCategory {
    FEATURED,
    CASH
}

enum class BillingConnectionState(val label: String) {
    CONNECTING("CONNECTING"),
    READY("PLAY READY"),
    UNAVAILABLE("PREVIEW MODE"),
    ERROR("RETRY BILLING")
}

enum class AdPlacement(
    val id: String,
    val title: String,
    val rewardSummary: String
) {
    DOUBLE_RACE_REWARD(
        id = "rewarded_double_race_cash",
        title = "2× RACE PAYOUT",
        rewardSummary = "Double your finish prize and takedown bounty after watching one short sponsor clip."
    ),
    SECOND_CHANCE_REVIVE(
        id = "rewarded_second_chance",
        title = "EMERGENCY TOW",
        rewardSummary = "Restore 65% chassis integrity and continue the pursuit after one sponsor clip."
    ),
    FREE_CASH_DROP(
        id = "rewarded_free_cash_drop",
        title = "PIT CREW SPONSOR",
        rewardSummary = "Collect +$450 street cash instantly after one short sponsor clip (max 5/day)."
    ),
    DAILY_MISSION_BOOST(
        id = "rewarded_mission_boost",
        title = "BOUNTY BOOST",
        rewardSummary = "Add +120 Road Pass XP toward Season 01 rewards after one sponsor clip."
    )
}

@Immutable
data class StoreProduct(
    val sku: String,
    val type: StoreProductType,
    val category: StoreCategory,
    val title: String,
    val subtitle: String,
    val formattedPrice: String,
    val perks: List<String>,
    val badge: String? = null,
    val cashGrant: Int = 0,
    val isConsumable: Boolean = false
)

@Immutable
data class Entitlements(
    val isProVip: Boolean = false,
    val noAds: Boolean = false,
    val hasSeasonPass: Boolean = false,
    val doubleCashActive: Boolean = false,
    val ownedStarterPack: Boolean = false
) {
    val hasDoubleCash: Boolean
        get() = isProVip || doubleCashActive

    val adsRemoved: Boolean
        get() = isProVip || noAds

    val vipPassUnlocked: Boolean
        get() = isProVip || hasSeasonPass
}

sealed interface PurchaseOutcome {
    data class Verified(val sku: String, val orderId: String) : PurchaseOutcome
    data class PendingPlaySetup(val product: StoreProduct, val reason: String) : PurchaseOutcome
    data class Cancelled(val sku: String) : PurchaseOutcome
    data class Failed(val sku: String, val message: String) : PurchaseOutcome
}

@Immutable
data class DailyRewardDay(
    val day: Int,
    val label: String,
    val cashReward: Int,
    val passXpReward: Int,
    val isGrandPrize: Boolean = false
)

enum class MissionKind {
    WIN_RACES,
    SIGNAL_BAITS,
    NEAR_MISSES,
    TAKEDOWNS,
    SHORTCUTS,
    COMPLETE_RACES,
    TOP_SPEED_MPH
}

@Immutable
data class DailyMission(
    val id: String,
    val kind: MissionKind,
    val title: String,
    val description: String,
    val target: Int,
    val progress: Int = 0,
    val cashReward: Int,
    val passXpReward: Int,
    val claimed: Boolean = false
) {
    val isComplete: Boolean
        get() = progress >= target

    val canClaim: Boolean
        get() = isComplete && !claimed

    val fraction: Float
        get() = (progress.toFloat() / target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class RoadPassTier(
    val tier: Int,
    val xpRequired: Int,
    val freeLabel: String,
    val freeCash: Int,
    val vipLabel: String,
    val vipCash: Int,
    val vipHighlight: String? = null
)

@Immutable
data class StoreNoticeDialog(
    val title: String,
    val skuOrPlacement: String,
    val priceBadge: String?,
    val body: String,
    val perks: List<String> = emptyList(),
    val footerNote: String
)

@Immutable
data class MonetizationUiState(
    val billingState: BillingConnectionState = BillingConnectionState.UNAVAILABLE,
    val billingStatusNote: String = "Connect Google Play Console to activate live checkout.",
    val entitlements: Entitlements = Entitlements(),
    val catalog: List<StoreProduct> = MonetizationConfig.products,
    val roadPassXp: Int = 0,
    val claimedFreeTiers: Set<Int> = emptySet(),
    val claimedVipTiers: Set<Int> = emptySet(),
    val dailyStreakDay: Int = 1, // 1..7 active streak slot
    val dailyClaimedToday: Boolean = false,
    val lastDailyClaimEpochDay: Long = -1L,
    val missionsEpochDay: Long = -1L,
    val dailyMissions: List<DailyMission> = MonetizationConfig.buildDailyMissions(0L),
    val rewardedAdsWatchedToday: Int = 0,
    val rewardedAdsEpochDay: Long = -1L,
    val pendingDialog: StoreNoticeDialog? = null,
    val toastMessage: String? = null
) {
    val currentPassTier: Int
        get() {
            var reached = 0
            for (tier in MonetizationConfig.roadPassTiers) {
                if (roadPassXp >= tier.xpRequired) reached = tier.tier
            }
            return reached
        }

    val nextTierXp: Int
        get() {
            val next = MonetizationConfig.roadPassTiers.firstOrNull { it.xpRequired > roadPassXp }
            return next?.xpRequired ?: MonetizationConfig.roadPassTiers.last().xpRequired
        }

    val prevTierXp: Int
        get() {
            val reached = MonetizationConfig.roadPassTiers.lastOrNull { it.xpRequired <= roadPassXp }
            return reached?.xpRequired ?: 0
        }

    val tierProgressFraction: Float
        get() {
            val max = MonetizationConfig.roadPassTiers.last().xpRequired
            if (roadPassXp >= max) return 1f
            val span = (nextTierXp - prevTierXp).coerceAtLeast(1)
            return ((roadPassXp - prevTierXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    val remainingDailyAds: Int
        get() = (MonetizationConfig.MAX_REWARDED_ADS_PER_DAY - rewardedAdsWatchedToday).coerceAtLeast(0)

    val claimableDailyReward: Boolean
        get() = !dailyClaimedToday

    val claimableMissionsCount: Int
        get() = dailyMissions.count { it.canClaim }

    val claimablePassCount: Int
        get() = MonetizationConfig.roadPassTiers.count { tier ->
            val unlocked = roadPassXp >= tier.xpRequired
            unlocked && (tier.tier !in claimedFreeTiers || (entitlements.vipPassUnlocked && tier.tier !in claimedVipTiers))
        }

    val claimableCount: Int
        get() = (if (claimableDailyReward) 1 else 0) + claimableMissionsCount + claimablePassCount
}
