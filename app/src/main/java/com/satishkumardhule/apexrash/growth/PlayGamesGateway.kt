package com.satishkumardhule.apexrash.growth

import android.app.Activity
import com.google.android.gms.games.PlayGames
import com.satishkumardhule.apexrash.BuildConfig
import java.lang.ref.WeakReference

/**
 * Google Play Games Services v2 leaderboard & achievement contract.
 * Replace placeholder IDs with live Play Console IDs once Play Games is linked.
 */
enum class HighwayLeaderboard(val idPlaceholder: String, val title: String) {
    WEEKLY_HIGHWAY_SCORE("LB_WEEKLY_HIGHWAY_SCORE", "Weekly Highway Score"),
    LONGEST_POLICE_EVASION("LB_LONGEST_POLICE_EVASION", "Longest Police Evasion"),
    MOST_BLOCKERS_BAITED("LB_MOST_BLOCKERS_BAITED", "Most Petty Blockers Baited")
}

data class HighwayAchievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean
)

data class PlayerCareerStats(
    val totalWins: Int = 0,
    val totalRaces: Int = 0,
    val totalBaits: Int = 0,
    val totalTakedowns: Int = 0,
    val totalExitsCleared: Int = 0,
    val totalNearMisses: Int = 0,
    val bestSpeedMph: Int = 0,
    val maxHeatEvaded: Int = 0,
    val garageUpgrades: Int = 0,
    val dailyChallengesDone: Int = 0,
    val clipsShared: Int = 0,
    val loginStreakDays: Int = 0
)

object PlayGamesCatalog {
    fun evaluateAchievements(s: PlayerCareerStats): List<HighwayAchievement> = listOf(
        HighwayAchievement("ach_first_win", "First Flag", "Win your first 4-lane highway race", s.totalWins >= 1),
        HighwayAchievement("ach_win_10", "Highway Boss", "Win 10 races across global circuits", s.totalWins >= 10),
        HighwayAchievement("ach_first_bait", "Mind Games", "Bait your first Petty-Blocker AI with a blinker", s.totalBaits >= 1),
        HighwayAchievement("ach_bait_10", "Signal Tactician", "Bait 10 stubborn blockers into missing your lane", s.totalBaits >= 10),
        HighwayAchievement("ach_bait_50", "Traffic Puppeteer", "Bait 50 Petty-Blocker AI drivers", s.totalBaits >= 50),
        HighwayAchievement("ach_first_ko", "Metal Crunch", "Score your first takedown on the highway", s.totalTakedowns >= 1),
        HighwayAchievement("ach_ko_25", "Wrecking Crew", "Wreck 25 rival or interceptor sedans", s.totalTakedowns >= 25),
        HighwayAchievement("ach_exit_5", "Clean Exit", "Execute 5 clean or aggressive exit cuts", s.totalExitsCleared >= 5),
        HighwayAchievement("ach_near_25", "Paint Scraper", "Log 25 high-speed near misses", s.totalNearMisses >= 25),
        HighwayAchievement("ach_spd_150", "Triple-Digit Club", "Hit 150 MPH in a sedan", s.bestSpeedMph >= 150),
        HighwayAchievement("ach_spd_180", "Terminal Velocity", "Hit 180 MPH on any circuit", s.bestSpeedMph >= 180),
        HighwayAchievement("ach_heat_3", "Ghost Protocol", "Evade a Heat Level 3 interceptor squad", s.maxHeatEvaded >= 3),
        HighwayAchievement("ach_tuner", "Garage Wrench", "Install your first performance upgrade", s.garageUpgrades >= 1),
        HighwayAchievement("ach_daily_3", "Daily Commuter", "Finish 3 Daily Seeded Circuits", s.dailyChallengesDone >= 3),
        HighwayAchievement("ach_share_1", "Director's Cut", "Share your first 9:16 replay clip", s.clipsShared >= 1),
        HighwayAchievement("ach_streak_7", "Week Warrior", "Reach a 7-day login streak", s.loginStreakDays >= 7)
    )
}

interface PlayGamesGateway {
    fun attachActivity(activity: Activity?)
    fun submitScore(leaderboard: HighwayLeaderboard, score: Long)
    fun unlockAchievement(achievementId: String)
}

class NoOpPlayGamesGateway : PlayGamesGateway {
    override fun attachActivity(activity: Activity?) = Unit
    override fun submitScore(leaderboard: HighwayLeaderboard, score: Long) = Unit
    override fun unlockAchievement(achievementId: String) = Unit
}

/**
 * Google Play Games Services v2 gateway wired for leaderboards and achievements.
 * Submits cleanly only when [BuildConfig.ENABLE_LIVE_MONETIZATION] is true and a host [Activity] is bound.
 */
class PlayGamesV2Gateway : PlayGamesGateway {
    private var activityRef = WeakReference<Activity?>(null)

    override fun attachActivity(activity: Activity?) {
        activityRef = WeakReference(activity)
    }

    override fun submitScore(leaderboard: HighwayLeaderboard, score: Long) {
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION || score <= 0L) return
        val activity = activityRef.get() ?: return
        runCatching {
            PlayGames.getLeaderboardsClient(activity).submitScore(leaderboard.idPlaceholder, score)
        }
    }

    override fun unlockAchievement(achievementId: String) {
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION || achievementId.isBlank()) return
        val activity = activityRef.get() ?: return
        runCatching {
            PlayGames.getAchievementsClient(activity).unlock(achievementId)
        }
    }
}
