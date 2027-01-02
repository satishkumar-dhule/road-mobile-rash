package com.satishkumardhule.apexrash.monetization

import android.content.SharedPreferences

/**
 * Dedicated SharedPreferences store for entitlements, Season 01 Road Pass XP/claims,
 * 7-day login streak, rotating daily bounties, and rewarded-ad cap timestamps.
 */
class MonetizationRepository(private val prefs: SharedPreferences) {

    fun currentEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    fun loadEntitlements(): Entitlements = Entitlements(
        isProVip = prefs.getBoolean(KEY_VIP, false),
        noAds = prefs.getBoolean(KEY_NO_ADS, false),
        hasSeasonPass = prefs.getBoolean(KEY_SEASON_PASS, false),
        doubleCashActive = prefs.getBoolean(KEY_DOUBLE_CASH, false),
        ownedStarterPack = prefs.getBoolean(KEY_STARTER_PACK, false)
    )

    fun saveEntitlements(e: Entitlements) {
        prefs.edit()
            .putBoolean(KEY_VIP, e.isProVip)
            .putBoolean(KEY_NO_ADS, e.noAds)
            .putBoolean(KEY_SEASON_PASS, e.hasSeasonPass)
            .putBoolean(KEY_DOUBLE_CASH, e.doubleCashActive)
            .putBoolean(KEY_STARTER_PACK, e.ownedStarterPack)
            .apply()
    }

    fun loadState(billingState: BillingConnectionState = BillingConnectionState.UNAVAILABLE): MonetizationUiState {
        val today = currentEpochDay()
        val entitlements = loadEntitlements()
        val passXp = prefs.getInt(KEY_PASS_XP, 0).coerceAtLeast(0)
        val claimedFree = decodeIntSet(prefs.getString(KEY_CLAIMED_FREE_TIERS, null))
        val claimedVip = decodeIntSet(prefs.getString(KEY_CLAIMED_VIP_TIERS, null))

        val lastDaily = prefs.getLong(KEY_LAST_DAILY_EPOCH_DAY, -1L)
        val storedStreak = prefs.getInt(KEY_DAILY_STREAK_DAY, 1).coerceIn(1, 7)
        val claimedToday = lastDaily == today
        val resolvedStreak = when {
            claimedToday -> storedStreak
            lastDaily == today - 1L -> if (storedStreak >= 7) 1 else storedStreak + 1
            lastDaily < 0L -> 1
            else -> 1 // streak reset after missed day
        }

        val savedMissionDay = prefs.getLong(KEY_MISSIONS_EPOCH_DAY, -1L)
        val missions = if (savedMissionDay == today) {
            MonetizationConfig.buildDailyMissions(today).map { template ->
                val prog = prefs.getInt(missionProgKey(template.id), 0).coerceIn(0, template.target)
                val claimed = prefs.getBoolean(missionClaimKey(template.id), false)
                template.copy(progress = prog, claimed = claimed)
            }
        } else {
            // Rotate daily bounties cleanly on day rollover
            val fresh = MonetizationConfig.buildDailyMissions(today)
            persistMissions(today, fresh)
            fresh
        }

        val savedAdDay = prefs.getLong(KEY_ADS_EPOCH_DAY, -1L)
        val watchedToday = if (savedAdDay == today) prefs.getInt(KEY_ADS_COUNT_TODAY, 0).coerceAtLeast(0) else 0

        return MonetizationUiState(
            billingState = billingState,
            entitlements = entitlements,
            roadPassXp = passXp,
            claimedFreeTiers = claimedFree,
            claimedVipTiers = claimedVip,
            dailyStreakDay = resolvedStreak,
            dailyClaimedToday = claimedToday,
            lastDailyClaimEpochDay = lastDaily,
            missionsEpochDay = today,
            dailyMissions = missions,
            rewardedAdsWatchedToday = watchedToday,
            rewardedAdsEpochDay = today
        )
    }

    fun saveRoadPass(xp: Int, claimedFree: Set<Int>, claimedVip: Set<Int>) {
        prefs.edit()
            .putInt(KEY_PASS_XP, xp.coerceAtLeast(0))
            .putString(KEY_CLAIMED_FREE_TIERS, encodeIntSet(claimedFree))
            .putString(KEY_CLAIMED_VIP_TIERS, encodeIntSet(claimedVip))
            .apply()
    }

    fun saveDailyCheckIn(streakDay: Int, epochDay: Long) {
        prefs.edit()
            .putInt(KEY_DAILY_STREAK_DAY, streakDay.coerceIn(1, 7))
            .putLong(KEY_LAST_DAILY_EPOCH_DAY, epochDay)
            .apply()
    }

    fun persistMissions(epochDay: Long, missions: List<DailyMission>) {
        val editor = prefs.edit().putLong(KEY_MISSIONS_EPOCH_DAY, epochDay)
        missions.forEach { m ->
            editor.putInt(missionProgKey(m.id), m.progress.coerceIn(0, m.target))
            editor.putBoolean(missionClaimKey(m.id), m.claimed)
        }
        editor.apply()
    }

    fun loadLastAdEpochSec(): Long = prefs.getLong(KEY_LAST_AD_EPOCH_SEC, 0L)

    fun recordAdWatched(epochDay: Long, countToday: Int, epochSec: Long) {
        prefs.edit()
            .putLong(KEY_ADS_EPOCH_DAY, epochDay)
            .putInt(KEY_ADS_COUNT_TODAY, countToday.coerceAtLeast(0))
            .putLong(KEY_LAST_AD_EPOCH_SEC, epochSec)
            .apply()
    }

    private fun missionProgKey(id: String) = "mission_prog_$id"
    private fun missionClaimKey(id: String) = "mission_claim_$id"

    private fun encodeIntSet(set: Set<Int>): String =
        set.sorted().joinToString(",")

    private fun decodeIntSet(raw: String?): Set<Int> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    private companion object {
        const val KEY_VIP = "ent_vip"
        const val KEY_NO_ADS = "ent_no_ads"
        const val KEY_SEASON_PASS = "ent_season_01"
        const val KEY_DOUBLE_CASH = "ent_double_cash"
        const val KEY_STARTER_PACK = "ent_starter_pack"
        const val KEY_PASS_XP = "pass_xp"
        const val KEY_CLAIMED_FREE_TIERS = "pass_claimed_free"
        const val KEY_CLAIMED_VIP_TIERS = "pass_claimed_vip"
        const val KEY_DAILY_STREAK_DAY = "daily_streak_day"
        const val KEY_LAST_DAILY_EPOCH_DAY = "daily_last_epoch_day"
        const val KEY_MISSIONS_EPOCH_DAY = "missions_epoch_day"
        const val KEY_ADS_EPOCH_DAY = "ads_epoch_day"
        const val KEY_ADS_COUNT_TODAY = "ads_count_today"
        const val KEY_LAST_AD_EPOCH_SEC = "ads_last_epoch_sec"
    }
}
