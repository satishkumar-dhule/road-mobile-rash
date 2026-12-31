package com.satishkumardhule.apexrash.monetization

import kotlin.math.abs

/**
 * Single source of truth for Google Play Console SKUs, AdMob mediation placement IDs,
 * Season 01 Road Pass progression, 7-day login streak, and rotating Daily Bounties.
 *
 * Replace the ad unit IDs with your live AdMob / Mediation unit IDs before release.
 */
object MonetizationConfig {
    const val SEASON_ID = "SEASON 01"
    const val SEASON_TITLE = "SIGNAL SYNDICATE"
    const val MAX_REWARDED_ADS_PER_DAY = 5
    const val REWARDED_AD_COOLDOWN_SEC = 20L
    const val FREE_AD_CASH_DROP = 450
    const val FREE_AD_PASS_XP = 120

    // Play Console Managed Products & Subscriptions
    const val SKU_VIP_PASS = "roadslam_vip_pass"
    const val SKU_REMOVE_ADS = "roadslam_remove_ads"
    const val SKU_STARTER_BUNDLE = "roadslam_starter_bundle"
    const val SKU_DOUBLE_CASH = "roadslam_double_cash"
    const val SKU_SEASON_01_VIP = "roadslam_season_01_vip"
    const val SKU_CASH_SMALL = "roadslam_cash_small"
    const val SKU_CASH_MEDIUM = "roadslam_cash_medium"
    const val SKU_CASH_LARGE = "roadslam_cash_large"
    const val SKU_CASH_VAULT = "roadslam_cash_vault"

    // AdMob / Mediation placeholder unit identifiers (configured server-side / Play release)
    val adUnitPlaceholders: Map<AdPlacement, String> = mapOf(
        AdPlacement.DOUBLE_RACE_REWARD to "ADMOB_UNIT_DOUBLE_REWARD",
        AdPlacement.SECOND_CHANCE_REVIVE to "ADMOB_UNIT_SECOND_CHANCE",
        AdPlacement.FREE_CASH_DROP to "ADMOB_UNIT_FREE_CASH",
        AdPlacement.DAILY_MISSION_BOOST to "ADMOB_UNIT_MISSION_BOOST"
    )

    val products: List<StoreProduct> = listOf(
        StoreProduct(
            sku = SKU_VIP_PASS,
            type = StoreProductType.SUBS,
            category = StoreCategory.FEATURED,
            title = "APEX VIP PASS",
            subtitle = "Monthly Membership • Cancel Anytime",
            formattedPrice = "$4.99 / mo",
            badge = "PRO CLUB",
            perks = listOf(
                "Zero forced ads & instant sponsor bonuses",
                "Permanent 2× cash payouts on every race",
                "Season 01 Road Pass VIP track unlocked"
            )
        ),
        StoreProduct(
            sku = SKU_STARTER_BUNDLE,
            type = StoreProductType.INAPP,
            category = StoreCategory.FEATURED,
            title = "STREET STARTER PACK",
            subtitle = "One-Time Garage Launch Bundle",
            formattedPrice = "$2.99",
            badge = "BEST VALUE",
            cashGrant = 12000,
            perks = listOf(
                "+$12,000 immediate tuning bankroll",
                "Permanent Ad Removal included",
                "Priority boost for early Tier 2 upgrades"
            )
        ),
        StoreProduct(
            sku = SKU_REMOVE_ADS,
            type = StoreProductType.INAPP,
            category = StoreCategory.FEATURED,
            title = "REMOVE ADS",
            subtitle = "One-Time License",
            formattedPrice = "$3.99",
            badge = "CLEAN HUD",
            perks = listOf(
                "Disables all interstitial placements permanently",
                "Keeps optional rewarded sponsor drops available"
            )
        ),
        StoreProduct(
            sku = SKU_DOUBLE_CASH,
            type = StoreProductType.INAPP,
            category = StoreCategory.FEATURED,
            title = "2× CASH FOREVER",
            subtitle = "One-Time Career Multiplier",
            formattedPrice = "$4.99",
            badge = "TURBO ECON",
            perks = listOf(
                "Doubles race prizes, streaks & boss bounties",
                "Active across all 56 global circuits"
            )
        ),
        StoreProduct(
            sku = SKU_SEASON_01_VIP,
            type = StoreProductType.INAPP,
            category = StoreCategory.FEATURED,
            title = "ROAD PASS VIP",
            subtitle = "Season 01 • $SEASON_TITLE",
            formattedPrice = "$5.99",
            badge = "10 TIERS",
            perks = listOf(
                "Unlocks all 10 VIP reward tiers retroactively",
                "Up to +$48,500 bonus career cash"
            )
        ),
        StoreProduct(
            sku = SKU_CASH_SMALL,
            type = StoreProductType.INAPP,
            category = StoreCategory.CASH,
            title = "CREW STASH",
            subtitle = "+$2,500 Street Cash",
            formattedPrice = "$0.99",
            cashGrant = 2500,
            isConsumable = true,
            perks = listOf("Instant garage delivery", "Enough for Stage 2 tune")
        ),
        StoreProduct(
            sku = SKU_CASH_MEDIUM,
            type = StoreProductType.INAPP,
            category = StoreCategory.CASH,
            title = "TUNER CRATE",
            subtitle = "+$8,000 Street Cash",
            formattedPrice = "$2.99",
            badge = "POPULAR",
            cashGrant = 8000,
            isConsumable = true,
            perks = listOf("Instant garage delivery", "+15% bonus value vs stash")
        ),
        StoreProduct(
            sku = SKU_CASH_LARGE,
            type = StoreProductType.INAPP,
            category = StoreCategory.CASH,
            title = "SYNDICATE BAG",
            subtitle = "+$25,000 Street Cash",
            formattedPrice = "$6.99",
            badge = "+30% BONUS",
            cashGrant = 25000,
            isConsumable = true,
            perks = listOf("Instant garage delivery", "Unlocks Tier 3–4 machines")
        ),
        StoreProduct(
            sku = SKU_CASH_VAULT,
            type = StoreProductType.INAPP,
            category = StoreCategory.CASH,
            title = "APEX VAULT",
            subtitle = "+$75,000 Street Cash",
            formattedPrice = "$14.99",
            badge = "BEST VALUE",
            cashGrant = 75000,
            isConsumable = true,
            perks = listOf("Instant garage delivery", "Max out multiple flagship builds")
        )
    )

    val dailyRewards: List<DailyRewardDay> = listOf(
        DailyRewardDay(day = 1, label = "DAY 1", cashReward = 350, passXpReward = 80),
        DailyRewardDay(day = 2, label = "DAY 2", cashReward = 500, passXpReward = 100),
        DailyRewardDay(day = 3, label = "DAY 3", cashReward = 750, passXpReward = 120),
        DailyRewardDay(day = 4, label = "DAY 4", cashReward = 1000, passXpReward = 150),
        DailyRewardDay(day = 5, label = "DAY 5", cashReward = 1400, passXpReward = 180),
        DailyRewardDay(day = 6, label = "DAY 6", cashReward = 1900, passXpReward = 220),
        DailyRewardDay(day = 7, label = "DAY 7", cashReward = 3500, passXpReward = 400, isGrandPrize = true)
    )

    val roadPassTiers: List<RoadPassTier> = listOf(
        RoadPassTier(1, 200, "+$500", 500, "+$1,500", 1500),
        RoadPassTier(2, 450, "+$750", 750, "+$2,200", 2200),
        RoadPassTier(3, 750, "+$1,000", 1000, "+$3,000", 3000, "Tuner Bonus"),
        RoadPassTier(4, 1100, "+$1,300", 1300, "+$3,800", 3800),
        RoadPassTier(5, 1500, "+$1,800", 1800, "+$4,800", 4800, "Mid-Season Crate"),
        RoadPassTier(6, 1950, "+$2,200", 2200, "+$5,500", 5500),
        RoadPassTier(7, 2450, "+$2,600", 2600, "+$6,500", 6500),
        RoadPassTier(8, 3000, "+$3,200", 3200, "+$7,200", 7200, "Elite Payout"),
        RoadPassTier(9, 3600, "+$4,000", 4000, "+$8,000", 8000),
        RoadPassTier(10, 4300, "+$6,000", 6000, "+$12,000", 12000, "Apex Finale")
    )

    private val missionPool: List<DailyMission> = listOf(
        DailyMission(
            id = "win_1",
            kind = MissionKind.WIN_RACES,
            title = "CHECKERED FLAG",
            description = "Finish 1st on any circuit",
            target = 1,
            cashReward = 900,
            passXpReward = 220
        ),
        DailyMission(
            id = "bait_3",
            kind = MissionKind.SIGNAL_BAITS,
            title = "SIGNAL BAITER",
            description = "Bait 3 petty blockers with turn signals",
            target = 3,
            cashReward = 750,
            passXpReward = 180
        ),
        DailyMission(
            id = "near_8",
            kind = MissionKind.NEAR_MISSES,
            title = "RAZOR MARGIN",
            description = "Log 8 high-speed near misses",
            target = 8,
            cashReward = 650,
            passXpReward = 160
        ),
        DailyMission(
            id = "ko_4",
            kind = MissionKind.TAKEDOWNS,
            title = "ROAD ENFORCER",
            description = "Score 4 rival takedowns",
            target = 4,
            cashReward = 850,
            passXpReward = 210
        ),
        DailyMission(
            id = "shortcut_2",
            kind = MissionKind.SHORTCUTS,
            title = "BYPASS RUNNER",
            description = "Take 2 branching shortcut forks",
            target = 2,
            cashReward = 700,
            passXpReward = 175
        ),
        DailyMission(
            id = "race_2",
            kind = MissionKind.COMPLETE_RACES,
            title = "HIGHWAY GRIND",
            description = "Complete 2 full circuit runs",
            target = 2,
            cashReward = 600,
            passXpReward = 150
        ),
        DailyMission(
            id = "speed_165",
            kind = MissionKind.TOP_SPEED_MPH,
            title = "REDLINE CLUB",
            description = "Reach 165 MPH in a single run",
            target = 165,
            cashReward = 800,
            passXpReward = 200
        )
    )

    fun buildDailyMissions(epochDay: Long): List<DailyMission> {
        val count = missionPool.size
        val start = abs((epochDay * 3L) % count).toInt()
        return listOf(
            missionPool[start],
            missionPool[(start + 2) % count],
            missionPool[(start + 4) % count]
        )
    }

    fun productBySku(sku: String): StoreProduct? = products.firstOrNull { it.sku == sku }
}
