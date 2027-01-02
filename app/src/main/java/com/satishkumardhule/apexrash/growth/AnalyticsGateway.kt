package com.satishkumardhule.apexrash.growth

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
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
    fun recordNonFatal(throwable: Throwable) = Unit
}

/**
 * Safe hybrid analytics & Crashlytics sink: records recent events in a bounded ring buffer
 * (verifiable in pure-JVM tests) and forwards live events to Firebase Analytics + Crashlytics
 * automatically whenever `google-services.json` is attached.
 */
class LocalAnalyticsGateway(private val context: Context? = null) : AnalyticsGateway {
    private val lock = Any()
    private val history = ArrayDeque<FunnelEvent>(MAX_HISTORY)

    private fun isFirebaseReady(): Boolean {
        val ctx = context ?: return false
        return runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)
    }

    override fun log(event: FunnelEvent) {
        synchronized(lock) {
            if (history.size >= MAX_HISTORY) history.removeFirst()
            history.addLast(event)
        }
        val ctx = context
        if (ctx != null && isFirebaseReady()) {
            runCatching {
                val bundle = Bundle().apply {
                    event.params.forEach { (k, v) -> putString(k, v) }
                }
                FirebaseAnalytics.getInstance(ctx).logEvent(event.name, bundle)
            }
        }
        if (BuildConfig.DEBUG) {
            runCatching { Log.d(TAG, "event=${event.name} params=${event.params}") }
        }
    }

    override fun recordNonFatal(throwable: Throwable) {
        if (isFirebaseReady()) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(throwable) }
        }
    }

    fun recentEvents(): List<FunnelEvent> = synchronized(lock) { history.toList() }

    fun clear() = synchronized(lock) { history.clear() }

    companion object {
        private const val TAG = "RoadSlamAnalytics"
        private const val MAX_HISTORY = 128
    }
}
