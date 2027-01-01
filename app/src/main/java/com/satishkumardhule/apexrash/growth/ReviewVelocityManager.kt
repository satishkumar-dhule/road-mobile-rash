package com.satishkumardhule.apexrash.growth

/**
 * Peak-satisfaction Google Play In-App Review trigger gate.
 * Rules:
 *  - Never fires on app launch or after a crash/loss.
 *  - Fires only after the 2nd clean win / police evasion OR first Garage upgrade.
 *  - Enforces a strict 30-day local cooldown persisted via SharedPreferences.
 */
object ReviewVelocityManager {
    const val COOLDOWN_MS = 30L * 24L * 60L * 60L * 1000L
    const val MIN_CLEAN_WINS_OR_EVASIONS = 2

    fun shouldRequestReview(
        cleanWinsOrEvasions: Int,
        garageUpgrades: Int,
        lastPromptEpochMs: Long,
        nowEpochMs: Long,
        justLostOrCrashed: Boolean
    ): Boolean {
        if (justLostOrCrashed) return false
        val satisfiedMilestone = cleanWinsOrEvasions >= MIN_CLEAN_WINS_OR_EVASIONS || garageUpgrades >= 1
        if (!satisfiedMilestone) return false
        if (lastPromptEpochMs > 0L && (nowEpochMs - lastPromptEpochMs) < COOLDOWN_MS) return false
        return true
    }
}
