package com.satishkumardhule.apexrash.rash

import androidx.compose.ui.graphics.Color

enum class RashLicenseStatus(
    val badge: String,
    val subtitle: String,
    val accent: Color
) {
    VALID("ACTIVE", "STREET LEGAL", Color(0xFF2FB377)),
    PROBATION("PROBATION", "FINAL WARNING • 6+ PTS", Color(0xFFE5B23A)),
    CONFISCATED("CONFISCATED", "ILLEGAL RACES ONLY • PAY CASH", Color(0xFFD9303E))
}

data class StoryChapter(
    val number: Int,
    val code: String,
    val title: String,
    val handler: String,
    val briefing: String,
    val objectiveHint: String,
    val accent: Color
)

data class RashRiderProfile(
    val riderName: String = "KAI MERCER",
    val licenseNumber: String = "APX-8492-NY",
    val totalRaces: Int = 0,
    val totalWins: Int = 0,
    val totalPodiums: Int = 0,
    val totalWrecks: Int = 0,
    val totalArrests: Int = 0,
    val totalHitsLanded: Int = 0,
    val totalNearMisses: Int = 0,
    val totalShortcuts: Int = 0,
    val illegalRacesRun: Int = 0,
    val illegalRacesWon: Int = 0,
    val totalBailPaid: Int = 0,
    val totalCashEarnedCareer: Int = 0,
    val licensePoints: Int = 0,
    val licenseStatus: RashLicenseStatus = RashLicenseStatus.VALID,
    val storyChapter: Int = 1,
    val recentActivityLog: List<String> = emptyList()
)

data class RaceStatsBreakdown(
    val place: Int = 0,
    val totalRacers: Int = 8,
    val durationSec: Float = 0f,
    val topSpeedMph: Int = 0,
    val hitsLanded: Int = 0,
    val takedowns: Int = 0,
    val nearMisses: Int = 0,
    val shortcutsTaken: Int = 0,
    val speedTrapsHit: Int = 0,
    val copsHit: Int = 0,
    val signalsJumped: Int = 0,
    val penaltyPointsAdded: Int = 0,
    val entryFeePaid: Int = 0,
    val bailOrFinePaid: Int = 0,
    val illegalBonusCash: Int = 0,
    val wasIllegalRace: Boolean = false,
    val licenseStatusAfter: RashLicenseStatus = RashLicenseStatus.VALID,
    val licensePointsAfter: Int = 0,
    val licenseJustConfiscated: Boolean = false,
    val storyDispatch: String = ""
)

object RashStoryline {
    const val PROBATION_THRESHOLD = 6
    const val CONFISCATE_THRESHOLD = 12

    val chapters: List<StoryChapter> = listOf(
        StoryChapter(
            number = 1,
            code = "ACT I • THE COURIER",
            title = "EAST COAST HEAT",
            handler = "FIXER // VERA",
            briefing = "You walked away from licensed track racing to run midnight deliveries for the Blacktop Syndicate. Keep your tags clean—State Patrol already flagged your plates on the Manhattan expressway.",
            objectiveHint = "Win Tier 1–2 runs and keep license points under 12.",
            accent = Color(0xFFFFB74D)
        ),
        StoryChapter(
            number = 2,
            code = "ACT II • IRON & DUST",
            title = "CANYON SYNDICATE",
            handler = "FIXER // VERA",
            briefing = "Troopers locked the tollbooths out east, pushing the pack into canyon switchbacks and Himalayan ice passes. Arm up in the Garage—rivals ride with chains now.",
            objectiveHint = "Unlock 6+ circuits and upgrade chassis armor & melee steel.",
            accent = Color(0xFFFF8F2B)
        ),
        StoryChapter(
            number = 3,
            code = "ACT III • NO BADGES",
            title = "BLACK MARKET THROTTLE",
            handler = "BROKER // KNOX",
            briefing = "Speed traps, unmarked interceptors, and confiscated licenses turn clean highways into cash-only underground duels. Pay the buy-in at the gate or clear your name with the clerk.",
            objectiveHint = "Survive high-heat chases or dominate underground cash heats.",
            accent = Color(0xFF53A9DB)
        ),
        StoryChapter(
            number = 4,
            code = "ACT IV • GLOBAL BOUNTY",
            title = "CONTINENTAL FUGITIVE",
            handler = "BROKER // KNOX",
            briefing = "Seven regional bosses control the major routes across Asia, Europe, and the Americas. Take their crown in Tier 4–5 Boss Duels to break their grip.",
            objectiveHint = "Defeat regional Boss riders on flagship circuits.",
            accent = Color(0xFFD9303E)
        ),
        StoryChapter(
            number = 5,
            code = "ACT V • APEX CROWN",
            title = "BLACKTOP KINGPIN",
            handler = "SYNDICATE COUNCIL",
            briefing = "Every interceptor unit knows your exhaust note. You set the stakes, own the shortcuts, and dictate who leaves the starting grid upright.",
            objectiveHint = "Expand total wins, takedowns, and circuit records.",
            accent = Color(0xFF2FB377)
        )
    )

    fun computeChapterNumber(unlockedCount: Int, totalWins: Int, takedowns: Int): Int = when {
        totalWins >= 12 || unlockedCount >= 18 -> 5
        totalWins >= 7 || unlockedCount >= 12 -> 4
        totalWins >= 4 || takedowns >= 15 || unlockedCount >= 7 -> 3
        totalWins >= 2 || unlockedCount >= 4 -> 2
        else -> 1
    }

    fun chapterByNumber(number: Int): StoryChapter =
        chapters.firstOrNull { it.number == number } ?: chapters.first()

    fun riderRankTitle(profile: RashRiderProfile, totalTakedowns: Int): String = when {
        profile.licenseStatus == RashLicenseStatus.CONFISCATED && profile.illegalRacesWon >= 3 -> "UNDERGROUND PHANTOM"
        profile.licenseStatus == RashLicenseStatus.CONFISCATED -> "UNLICENSED OUTLAW"
        profile.totalWins >= 15 && totalTakedowns >= 40 -> "APEX KINGPIN"
        profile.totalWins >= 8 -> "SYNDICATE ENFORCER"
        profile.totalPodiums >= 4 -> "HIGHWAY DUELIST"
        profile.totalRaces >= 1 -> "STREET RUNNER"
        else -> "ROOKIE COURIER"
    }

    fun statusForPoints(points: Int, alreadyConfiscated: Boolean): RashLicenseStatus = when {
        alreadyConfiscated || points >= CONFISCATE_THRESHOLD -> RashLicenseStatus.CONFISCATED
        points >= PROBATION_THRESHOLD -> RashLicenseStatus.PROBATION
        else -> RashLicenseStatus.VALID
    }

    /**
     * When the rider's license is CONFISCATED, sanctioned races close and underground cash buy-ins apply.
     * Track 0 drops to $0 only when the rider is below $120 cash so a player can never get soft-locked.
     */
    fun entryFeeCash(track: RashTrack, licenseStatus: RashLicenseStatus, currentCash: Int): Int {
        if (licenseStatus != RashLicenseStatus.CONFISCATED) return 0
        val rawFee = 120 + (track.difficultyTier - 1).coerceIn(0, 4) * 75
        return if (track.index == 0 && currentCash < rawFee) 0 else rawFee
    }

    fun reinstateFeeCash(licensePoints: Int, licenseStatus: RashLicenseStatus): Int = when (licenseStatus) {
        RashLicenseStatus.VALID -> 0
        RashLicenseStatus.PROBATION -> 220 + licensePoints * 25
        RashLicenseStatus.CONFISCATED -> 480 + (licensePoints - CONFISCATE_THRESHOLD).coerceAtLeast(0) * 40
    }

    fun bailFineCash(track: RashTrack): Int = 140 + track.difficultyTier * 40

    fun finishDispatch(
        place: Int,
        isIllegal: Boolean,
        bossDefeated: Boolean,
        licenseJustConfiscated: Boolean,
        track: RashTrack
    ): String = when {
        licenseJustConfiscated ->
            "DMV flagged your plates off ${track.name} telemetry. Your license was REVOKED at the exit ramp—next heats are cash-only illegal runs."
        bossDefeated ->
            "Boss outrun in front of the syndicate. Word spreads fast from ${track.regionLabel}—nobody challenges your handlebars now."
        isIllegal && place <= 3 ->
            "Clean getaway on revoked tags. Knox wired your black-market cash payout before patrol choppers cleared the bridge."
        isIllegal ->
            "Underground buy-in burned, but you crossed the line ahead of the cruisers. Build up cash to pay the clerk or double down."
        place == 1 ->
            "First across the stripe on ${track.name}. Keep stacking cash—police scanners are already dialing up heat on the next corridor."
        place in 2..3 ->
            "Solid podium finish. Tune the bike in the Garage before the Syndicate escalates to faster regional interceptors."
        else ->
            "Finished in the pack. Land heavier takedowns and hit shortcut forks to break into the top three."
    }

    fun failDispatch(
        reason: String,
        isIllegal: Boolean,
        licenseJustConfiscated: Boolean,
        track: RashTrack
    ): String = when {
        reason == "BUSTED" && licenseJustConfiscated ->
            "State Patrol pinned you at the guardrail and CONFISCATED your license on the spot. Every run from here is illegal and strictly cash-only until reinstated."
        reason == "BUSTED" ->
            "Interceptors boxed you in under strobes on ${track.name}. You posted bail in cash—lay low or pay the clerk to clear your revoked license."
        isIllegal ->
            "Frame bent in an underground heat—no insurance, no tow. Salvage hauled your bike back to the alley."
        else ->
            "Bike totaled on ${track.name}. Upgrade chassis armor in the Garage so traffic impacts don't end the run."
    }
}
