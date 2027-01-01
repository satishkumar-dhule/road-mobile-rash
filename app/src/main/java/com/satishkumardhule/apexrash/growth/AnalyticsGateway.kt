package com.satishkumardhule.apexrash.growth

import android.util.Log
import com.satishkumardhule.apexrash.BuildConfig

/**
 * Strongly-typed core funnel & Android Vitals analytics events for Road Slam.
 */
sealed class FunnelEvent(val name: String, val params: Map<String, String> = emptyMap()) {
    data object FtueStart : FunnelEvent("ftue_start")
    data object FtueFirstBaitComplete : FunnelEvent("ftue_first_bait_complete")
    data class RaceStart(val trackId: Int, val isDaily: Boolean) : FunnelEvent(
        "race_start",
        mapOf("track_id" to trackId.toString(), "is_daily" to isDaily.toString())
    )
    data class RaceComplete(
        val trackId: Int,
        val place: Int,
        val baited: Int,
        val takedowns: Int
    ) : FunnelEvent(
        "race_complete",
        mapOf(
            "track_id" to trackId.toString(),
            "place" to place.toString(),
            "baited" to baited.toString(),
            "takedowns" to takedowns.toString()
        )
    )
    data class ReplayShared(val eventType: String) : FunnelEvent(
        "replay_shared",
        mapOf("highlight_type" to eventType)
    )
    data class DailyMissionClaimed(val missionId: String) : FunnelEvent(
        "daily_mission_claimed",
        mapOf("mission_id" to missionId)
    )
    data class GraphicsTierAutoDowngrade(val fromTier: String, val toTier: String, val p95Ms: Float) : FunnelEvent(
        "graphics_tier_auto_downgrade",
        mapOf(
            "from_tier" to fromTier,
            "to_tier" to toTier,
            "p95_ms" to "%.1f".format(p95Ms)
        )
    )
}

interface AnalyticsGateway {
    fun log(event: FunnelEvent)
}

/**
 * Safe zero-dependency analytics sink used when Firebase google-services.json is not attached.
 * Records recent events in a bounded ring buffer for testing & closed-test diagnostics.
 */
class LocalAnalyticsGateway : AnalyticsGateway {
    private val lock = Any()
    private val history = ArrayDeque<FunnelEvent>(MAX_HISTORY)

    override fun log(event: FunnelEvent) {
        synchronized(lock) {
            if (history.size >= MAX_HISTORY) history.removeFirst()
            history.addLast(event)
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "event=${event.name} params=${event.params}")
        }
    }

    fun recentEvents(): List<FunnelEvent> = synchronized(lock) { history.toList() }

    fun clear() = synchronized(lock) { history.clear() }

    companion object {
        private const val TAG = "RoadSlamAnalytics"
        private const val MAX_HISTORY = 128
    }
}
