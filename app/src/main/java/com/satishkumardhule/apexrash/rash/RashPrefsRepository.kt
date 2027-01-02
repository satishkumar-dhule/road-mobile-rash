package com.satishkumardhule.apexrash.rash

import android.content.SharedPreferences

internal data class PersistedSettings(
    val soundEnabled: Boolean,
    val engineEnabled: Boolean,
    val musicEnabled: Boolean,
    val hapticsEnabled: Boolean,
    val sfxVolume: Float,
    val engineVolume: Float,
    val musicVolume: Float,
    val hapticIntensity: Float,
    val calmMode: Boolean,
    val graphicsQuality: RashGraphicsQuality,
    val difficulty: RashDifficulty
)

internal data class PersistedEconomy(
    val winStreak: Int,
    val cash: Int,
    val totalTakedowns: Int,
    val topSpeedEver: Int,
    val bikeId: Int,
    val ownedBikeIds: Set<Int>,
    val operatorId: Int,
    val ownedOperatorIds: Set<Int>,
    val weapon: RashWeapon,
    val ownedWeapons: Set<RashWeapon>,
    val engineLevel: Int,
    val tiresLevel: Int,
    val handlingLevel: Int,
    val brakesLevel: Int,
    val armorLevel: Int,
    val nitroLevel: Int
)

/**
 * Single owner of all SharedPreferences reads and writes for Apex Rash.
 * Keeps persistence concerns completely decoupled from race physics and UI state.
 */
internal class RashPrefsRepository(private val prefs: SharedPreferences) {

    fun loadSettings(): PersistedSettings {
        val graphicsName = prefs.getString("graphics_quality", RashGraphicsQuality.AUTO.name)
        val graphicsQuality = RashGraphicsQuality.entries.firstOrNull { it.name == graphicsName }
            ?: RashGraphicsQuality.AUTO
        val difficultyName = prefs.getString("difficulty", RashDifficulty.STREET.name)
        val difficulty = RashDifficulty.entries.firstOrNull { it.name == difficultyName }
            ?: RashDifficulty.STREET
        return PersistedSettings(
            soundEnabled = prefs.getBoolean("sound", true),
            engineEnabled = prefs.getBoolean("engine_enabled", true),
            musicEnabled = prefs.getBoolean("music_enabled", true),
            hapticsEnabled = prefs.getBoolean("haptics", true),
            sfxVolume = prefs.getFloat("sfx_volume", 0.85f).coerceIn(0f, 1f),
            engineVolume = prefs.getFloat("engine_volume", 0.80f).coerceIn(0f, 1f),
            musicVolume = prefs.getFloat("music_volume", 0.72f).coerceIn(0f, 1f),
            hapticIntensity = prefs.getFloat("haptic_intensity", 0.85f).coerceIn(0f, 1f),
            calmMode = prefs.getBoolean("calm_mode", false),
            graphicsQuality = graphicsQuality,
            difficulty = difficulty
        )
    }

    fun loadEconomy(): PersistedEconomy {
        val ownedBikesRaw = prefs.getStringSet("owned_bikes", setOf("0")) ?: setOf("0")
        val ownedBikes = ownedBikesRaw.mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(0) }
        val ownedOpsRaw = prefs.getStringSet("owned_operators", setOf("0")) ?: setOf("0")
        val ownedOps = ownedOpsRaw.mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(0) }
        val weaponName = prefs.getString("weapon", RashWeapon.FISTS.name) ?: RashWeapon.FISTS.name
        val weapon = RashWeapon.entries.firstOrNull { it.name == weaponName } ?: RashWeapon.FISTS
        val ownedWeaponsRaw = prefs.getStringSet("owned_weapons", setOf(RashWeapon.FISTS.name))
            ?: setOf(RashWeapon.FISTS.name)
        val ownedWeapons = ownedWeaponsRaw
            .mapNotNull { name -> RashWeapon.entries.firstOrNull { it.name == name } }
            .toSet()
            .plus(RashWeapon.FISTS)

        val bikeId = prefs.getInt("bike_id", 0)
        val opId = prefs.getInt("operator_id", 0)
        return PersistedEconomy(
            winStreak = prefs.getInt("win_streak", 0).coerceAtLeast(0),
            cash = prefs.getInt("cash", 400),
            totalTakedowns = prefs.getInt("total_takedowns", 0),
            topSpeedEver = prefs.getInt("top_speed_ever", 0),
            bikeId = if (bikeId in ownedBikes) bikeId else 0,
            ownedBikeIds = ownedBikes,
            operatorId = if (opId in ownedOps) opId else 0,
            ownedOperatorIds = ownedOps,
            weapon = if (weapon in ownedWeapons) weapon else RashWeapon.FISTS,
            ownedWeapons = ownedWeapons,
            engineLevel = prefs.getInt("engine_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
            tiresLevel = prefs.getInt("tires_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
            handlingLevel = prefs.getInt("handling_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
            brakesLevel = prefs.getInt("brakes_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
            armorLevel = prefs.getInt("armor_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
            nitroLevel = prefs.getInt("nitro_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)
        )
    }

    fun saveEconomy(state: RashUiState) {
        prefs.edit()
            .putInt("cash", state.cash)
            .putInt("total_takedowns", state.totalTakedowns)
            .putInt("top_speed_ever", state.topSpeedEver)
            .putInt("bike_id", state.playerBikeId)
            .putStringSet("owned_bikes", state.ownedBikeIds.map { it.toString() }.toSet())
            .putInt("operator_id", state.selectedOperatorId)
            .putStringSet("owned_operators", state.ownedOperatorIds.map { it.toString() }.toSet())
            .putString("weapon", state.equippedWeapon.name)
            .putStringSet("owned_weapons", state.ownedWeapons.map { it.name }.toSet())
            .putInt("engine_lvl", state.engineLevel)
            .putInt("tires_lvl", state.tiresLevel)
            .putInt("handling_lvl", state.handlingLevel)
            .putInt("brakes_lvl", state.brakesLevel)
            .putInt("armor_lvl", state.armorLevel)
            .putInt("nitro_lvl", state.nitroLevel)
            .apply()
    }

    fun loadRiderProfile(): RashRiderProfile = RashRiderProfile(
        riderName = (prefs.getString("prof_name", "KAI MERCER") ?: "KAI MERCER").take(18),
        totalRaces = prefs.getInt("prof_races", 0).coerceAtLeast(0),
        totalWins = prefs.getInt("prof_wins", 0).coerceAtLeast(0),
        totalPodiums = prefs.getInt("prof_podiums", 0).coerceAtLeast(0),
        totalWrecks = prefs.getInt("prof_wrecks", 0).coerceAtLeast(0),
        totalArrests = prefs.getInt("prof_arrests", 0).coerceAtLeast(0),
        totalHitsLanded = prefs.getInt("prof_hits", 0).coerceAtLeast(0),
        totalNearMisses = prefs.getInt("prof_near_misses", 0).coerceAtLeast(0),
        totalShortcuts = prefs.getInt("prof_shortcuts", 0).coerceAtLeast(0),
        totalCashEarnedCareer = prefs.getInt("prof_cash_earned", 0).coerceAtLeast(0)
    )

    fun saveRiderProfile(profile: RashRiderProfile) {
        prefs.edit()
            .putString("prof_name", profile.riderName)
            .putInt("prof_races", profile.totalRaces)
            .putInt("prof_wins", profile.totalWins)
            .putInt("prof_podiums", profile.totalPodiums)
            .putInt("prof_wrecks", profile.totalWrecks)
            .putInt("prof_arrests", profile.totalArrests)
            .putInt("prof_hits", profile.totalHitsLanded)
            .putInt("prof_near_misses", profile.totalNearMisses)
            .putInt("prof_shortcuts", profile.totalShortcuts)
            .putInt("prof_cash_earned", profile.totalCashEarnedCareer)
            .apply()
    }

    fun loadControlConfig(): RashControlConfig {
        val modeName = prefs.getString("ctrl_steer_mode", RashSteerMode.JOYSTICK.name)
        val joyStyleName = prefs.getString("ctrl_joy_style", RashJoystickStyle.FLOATING.name)
        val handName = prefs.getString("ctrl_handedness", RashHandedness.STANDARD.name)
        return RashControlConfig(
            steerMode = RashSteerMode.entries.firstOrNull { it.name == modeName } ?: RashSteerMode.JOYSTICK,
            joystickStyle = RashJoystickStyle.entries.firstOrNull { it.name == joyStyleName } ?: RashJoystickStyle.FLOATING,
            handedness = RashHandedness.entries.firstOrNull { it.name == handName } ?: RashHandedness.STANDARD,
            steerSensitivity = prefs.getFloat("ctrl_sensitivity", 1.0f).coerceIn(0.60f, 1.65f),
            steerDeadzone = prefs.getFloat("ctrl_deadzone", 0.08f).coerceIn(0f, 0.22f),
            controlScale = prefs.getFloat("ctrl_scale", 1.0f).coerceIn(0.80f, 1.25f),
            hudOpacity = prefs.getFloat("ctrl_opacity", 0.90f).coerceIn(0.45f, 1.0f),
            roadDragEnabled = prefs.getBoolean("ctrl_road_drag", true),
            joystickBrakePull = prefs.getBoolean("ctrl_joy_brake", true),
            invertTilt = prefs.getBoolean("ctrl_invert_tilt", false),
            tiltZeroOffsetDeg = prefs.getFloat("ctrl_tilt_zero", 0f).coerceIn(-35f, 35f),
            steerYOffsetDp = prefs.getFloat("ctrl_steer_y", 0f).coerceIn(-24f, 20f),
            actionYOffsetDp = prefs.getFloat("ctrl_action_y", 0f).coerceIn(-24f, 20f)
        )
    }

    fun saveControlConfig(cfg: RashControlConfig) {
        prefs.edit()
            .putString("ctrl_steer_mode", cfg.steerMode.name)
            .putString("ctrl_joy_style", cfg.joystickStyle.name)
            .putString("ctrl_handedness", cfg.handedness.name)
            .putFloat("ctrl_sensitivity", cfg.steerSensitivity)
            .putFloat("ctrl_deadzone", cfg.steerDeadzone)
            .putFloat("ctrl_scale", cfg.controlScale)
            .putFloat("ctrl_opacity", cfg.hudOpacity)
            .putBoolean("ctrl_road_drag", cfg.roadDragEnabled)
            .putBoolean("ctrl_joy_brake", cfg.joystickBrakePull)
            .putBoolean("ctrl_invert_tilt", cfg.invertTilt)
            .putFloat("ctrl_tilt_zero", cfg.tiltZeroOffsetDeg)
            .putFloat("ctrl_steer_y", cfg.steerYOffsetDp)
            .putFloat("ctrl_action_y", cfg.actionYOffsetDp)
            .apply()
    }

    fun loadTrackRecords(): Map<Int, TrackRecord> {
        val map = mutableMapOf<Int, TrackRecord>()
        for (i in RashCatalog.tracks.indices) {
            val bestPlace = prefs.getInt("tr_place_$i", 0)
            val bestTime = prefs.getFloat("tr_time_$i", 0f)
            map[i] = TrackRecord(bestPlace = bestPlace, bestTimeSec = bestTime, unlocked = true)
        }
        return map
    }

    fun getBestPlace(trackIndex: Int): Int = prefs.getInt("tr_place_$trackIndex", 0)

    fun getBestTime(trackIndex: Int): Float = prefs.getFloat("tr_time_$trackIndex", 0f)

    /** Persists track finish result and returns true if this beat an existing best time. */
    fun saveRaceResult(trackIndex: Int, place: Int, raceTimeSec: Float, nextStreak: Int): Boolean {
        val prevBestPlace = getBestPlace(trackIndex)
        val prevBestTime = getBestTime(trackIndex)
        val isNewBestTime = prevBestTime == 0f || raceTimeSec < prevBestTime
        val edit = prefs.edit()
        if (prevBestPlace == 0 || place < prevBestPlace) {
            edit.putInt("tr_place_$trackIndex", place)
        }
        if (isNewBestTime) {
            edit.putFloat("tr_time_$trackIndex", raceTimeSec)
        }
        edit.putInt("win_streak", nextStreak).apply()
        return isNewBestTime && prevBestTime > 0f
    }

    fun saveBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun saveFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    fun saveInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    fun saveString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    // ── Growth, FTUE, Review Velocity & Daily Seeded Circuit persistence (all async apply()) ──
    fun isFtueCompleted(): Boolean = prefs.getBoolean("ftue_completed", false)
    fun markFtueCompleted() = prefs.edit().putBoolean("ftue_completed", true).apply()

    fun getLastReviewPromptMs(): Long = prefs.getLong("review_last_prompt_ms", 0L)
    fun saveLastReviewPromptMs(epochMs: Long) = prefs.edit().putLong("review_last_prompt_ms", epochMs).apply()

    fun getCleanWinsOrEvasions(): Int = prefs.getInt("clean_wins_or_evasions", 0).coerceAtLeast(0)
    fun incrementCleanWinsOrEvasions(): Int {
        val next = getCleanWinsOrEvasions() + 1
        prefs.edit().putInt("clean_wins_or_evasions", next).apply()
        return next
    }

    fun getGarageUpgradeCount(): Int = prefs.getInt("garage_upgrade_count", 0).coerceAtLeast(0)
    fun incrementGarageUpgradeCount(): Int {
        val next = getGarageUpgradeCount() + 1
        prefs.edit().putInt("garage_upgrade_count", next).apply()
        return next
    }

    fun getDailyChallengeEpochDay(): Long = prefs.getLong("daily_challenge_epoch", -1L)
    fun getDailyChallengeBestScore(): Int = prefs.getInt("daily_challenge_best_score", 0).coerceAtLeast(0)
    fun saveDailyChallengeResult(epochDay: Long, score: Int) {
        val savedDay = getDailyChallengeEpochDay()
        val best = if (savedDay == epochDay) maxOf(getDailyChallengeBestScore(), score) else score
        prefs.edit()
            .putLong("daily_challenge_epoch", epochDay)
            .putInt("daily_challenge_best_score", best)
            .apply()
    }

    fun getTotalBaits(): Int = prefs.getInt("career_total_baits", 0).coerceAtLeast(0)
    fun addTotalBaits(delta: Int): Int {
        val next = getTotalBaits() + delta.coerceAtLeast(0)
        prefs.edit().putInt("career_total_baits", next).apply()
        return next
    }

    fun getTotalExitsCleared(): Int = prefs.getInt("career_total_exits", 0).coerceAtLeast(0)
    fun addTotalExitsCleared(delta: Int): Int {
        val next = getTotalExitsCleared() + delta.coerceAtLeast(0)
        prefs.edit().putInt("career_total_exits", next).apply()
        return next
    }

    fun getMaxHeatEvaded(): Int = prefs.getInt("career_max_heat_evaded", 0).coerceAtLeast(0)
    fun updateMaxHeatEvaded(heat: Int): Int {
        val next = maxOf(getMaxHeatEvaded(), heat)
        prefs.edit().putInt("career_max_heat_evaded", next).apply()
        return next
    }

    fun getDailyChallengesDone(): Int = prefs.getInt("career_daily_done", 0).coerceAtLeast(0)
    fun incrementDailyChallengesDone(): Int {
        val next = getDailyChallengesDone() + 1
        prefs.edit().putInt("career_daily_done", next).apply()
        return next
    }

    fun getClipsShared(): Int = prefs.getInt("career_clips_shared", 0).coerceAtLeast(0)
    fun incrementClipsShared(): Int {
        val next = getClipsShared() + 1
        prefs.edit().putInt("career_clips_shared", next).apply()
        return next
    }
}
