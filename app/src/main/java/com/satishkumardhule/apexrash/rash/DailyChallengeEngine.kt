package com.satishkumardhule.apexrash.rash

import kotlin.math.abs

/**
 * Deterministic Daily Seeded Biome Challenge across all 56 global circuits.
 * Every player worldwide gets the exact same circuit & target score for a given UTC epoch day.
 */
data class DailyCircuitChallenge(
    val epochDay: Long,
    val trackIndex: Int,
    val trackName: String,
    val biomeBadge: String,
    val parScore: Int,
    val bonusCash: Int,
    val attemptedToday: Boolean = false,
    val bestScoreToday: Int = 0
)

object DailyChallengeEngine {
    const val DEFAULT_BONUS_CASH = 1250

    fun currentEpochDay(nowEpochMs: Long = System.currentTimeMillis()): Long =
        nowEpochMs / 86_400_000L

    fun buildForDay(
        epochDay: Long,
        tracks: List<RashTrack> = RashCatalog.tracks,
        lastAttemptedEpochDay: Long = -1L,
        bestScoreForSavedDay: Int = 0
    ): DailyCircuitChallenge {
        val safeTracks = tracks.ifEmpty { RashCatalog.tracks }
        // Multiplicative Knuth-style hash for wide biome variety across consecutive days
        val mix = abs((epochDay * 2654435761L) xor (epochDay ushr 3))
        val idx = (mix % safeTracks.size).toInt()
        val track = safeTracks[idx]
        val arch = TerrainArchetype.forTrack(track)
        val par = 1200 + (idx % 5) * 150 + (track.difficultyTier.coerceIn(1, 8) * 60)
        val attemptedToday = lastAttemptedEpochDay == epochDay
        return DailyCircuitChallenge(
            epochDay = epochDay,
            trackIndex = idx,
            trackName = track.name,
            biomeBadge = arch.name.replace('_', ' '),
            parScore = par,
            bonusCash = DEFAULT_BONUS_CASH,
            attemptedToday = attemptedToday,
            bestScoreToday = if (attemptedToday) bestScoreForSavedDay else 0
        )
    }

    fun computeRunScore(
        topSpeedMph: Int,
        baitedCount: Int,
        exitsCleared: Int,
        takedowns: Int,
        finishedFirst: Boolean
    ): Int = (topSpeedMph * 8) +
        (baitedCount * 320) +
        (exitsCleared * 280) +
        (takedowns * 400) +
        (if (finishedFirst) 600 else 0)
}
