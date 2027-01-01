package com.satishkumardhule.apexrash.rash

/**
 * First-60-Seconds playable onboarding sequence teaching Signal Trap's signature loop:
 * Steer -> Tap Right Turn Signal -> Bait Blocker & Cut Exit Ramp -> Nitro Police Escape -> Reward.
 */
enum class FtueStep(val hintText: String, val targetWindowSec: Float) {
    STEER("STEER LEFT OR RIGHT TO WEAVE TRAFFIC", 5f),
    SIGNAL_BAIT("TAP RIGHT SIGNAL TO BAIT THE BLOCKER", 15f),
    EXIT_CUT("BRAKE & CUT THE EXIT RAMP FOR +$375!", 22f),
    NITRO_ESCAPE("HIT NITRO TO SHAKE THE INTERCEPTOR", 30f),
    COMPLETE("GARAGE UNLOCKED • +$500 BONUS", 0f)
}

class FtueController(initiallyCompleted: Boolean = false) {
    var step: FtueStep = if (initiallyCompleted) FtueStep.COMPLETE else FtueStep.STEER
        private set

    val isCompleted: Boolean
        get() = step == FtueStep.COMPLETE

    var completionRewardPending: Boolean = false
        private set

    fun onSteerInput() {
        if (step == FtueStep.STEER) {
            step = FtueStep.SIGNAL_BAIT
        }
    }

    fun onSignalTapped() {
        if (step == FtueStep.SIGNAL_BAIT) {
            step = FtueStep.EXIT_CUT
        }
    }

    fun onExitCutOrBaitLanded() {
        if (step == FtueStep.EXIT_CUT || step == FtueStep.SIGNAL_BAIT) {
            step = FtueStep.NITRO_ESCAPE
        }
    }

    fun onNitroOrPoliceEscape() {
        if (step == FtueStep.NITRO_ESCAPE) {
            step = FtueStep.COMPLETE
            completionRewardPending = true
        }
    }

    fun consumeCompletionReward(): Int {
        if (!completionRewardPending) return 0
        completionRewardPending = false
        return FTUE_BONUS_CASH
    }

    fun resetForTest() {
        step = FtueStep.STEER
        completionRewardPending = false
    }

    companion object {
        const val FTUE_BONUS_CASH = 500
    }
}
