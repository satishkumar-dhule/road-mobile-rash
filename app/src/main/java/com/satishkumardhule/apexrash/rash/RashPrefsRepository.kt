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
        totalCashEarnedCareer = prefs.getInt("prof_cash_earned", 0).coerceAtLeast(0),
        totalCrownsEarnedCareer = prefs.getInt("prof_crowns_earned", 0).coerceAtLeast(0)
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
            .putInt("prof_crowns_earned", profile.totalCrownsEarnedCareer)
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
        val unlockedOpeners = mutableSetOf<String>()
        for (i in RashCatalog.tracks.indices) {
            val tr = RashCatalog.tracks[i]
            val bestPlace = prefs.getInt("tr_place_$i", 0)
            val bestTime = prefs.getFloat("tr_time_$i", 0f)
            val savedStars = prefs.getInt("tr_stars_$i", if (bestPlace == 1) 2 else if (bestPlace in 2..3) 1 else 0).coerceIn(0, 3)
            val prevPlace = prefs.getInt("tr_place_${i - 1}", 0)
            val isRegionOpener = unlockedOpeners.add(tr.worldRegion)
            val unlocked = i == 0 || isRegionOpener || (prevPlace in 1..3) || bestPlace > 0
            map[i] = TrackRecord(bestPlace = bestPlace, bestTimeSec = bestTime, unlocked = unlocked, stars = savedStars)
        }
        return map
    }

    fun getBestPlace(trackIndex: Int): Int = prefs.getInt("tr_place_$trackIndex", 0)

    fun getBestTime(trackIndex: Int): Float = prefs.getFloat("tr_time_$trackIndex", 0f)

    /** Persists track finish result and returns true if this beat an existing best time. */
    fun saveRaceResult(
        trackIndex: Int,
        place: Int,
        raceTimeSec: Float,
        nextStreak: Int,
        starsEarned: Int = 0
    ): Boolean {
        val prevBestPlace = getBestPlace(trackIndex)
        val prevBestTime = getBestTime(trackIndex)
        val prevStars = prefs.getInt("tr_stars_$trackIndex", 0)
        val isNewBestTime = prevBestTime == 0f || raceTimeSec < prevBestTime
        val edit = prefs.edit()
        if (prevBestPlace == 0 || place < prevBestPlace) {
            edit.putInt("tr_place_$trackIndex", place)
        }
        if (isNewBestTime) {
            edit.putFloat("tr_time_$trackIndex", raceTimeSec)
        }
        if (starsEarned > prevStars) {
            edit.putInt("tr_stars_$trackIndex", starsEarned.coerceIn(0, 3))
        }
        edit.putInt("win_streak", nextStreak).apply()
        return isNewBestTime && prevBestTime > 0f
    }

    data class PersistedLiveOps(
        val tokens: Int,
        val roadPassXp: Int,
        val roadPassVipUnlocked: Boolean,
        val claimedFreePassTiers: Set<Int>,
        val claimedVipPassTiers: Set<Int>,
        val vipActive: Boolean,
        val starterPackPurchased: Boolean,
        val rankedRating: Int,
        val selectedPaintId: String,
        val ownedPaintIds: Set<String>,
        val selectedUnderglowId: String,
        val ownedUnderglowIds: Set<String>,
        val selectedNitroFlameId: String,
        val ownedNitroFlameIds: Set<String>,
        val vanityPlateText: String,
        val loginStreakDay: Int,
        val lastLoginClaimEpochDay: Long,
        val dailySupplySpinDay: Long,
        val activeContracts: List<MissionContract>,
        val contractEpochDay: Long,
        val dailyFeaturedCompletedDay: Long,
        val vipDailyReviveDay: Long,
        val tutorialCompleted: Boolean
    )

    fun loadLiveOps(todayEpochDay: Long): PersistedLiveOps {
        val ownedPaints = (prefs.getStringSet("cos_owned_paints", setOf("stock")) ?: setOf("stock")).plus("stock")
        val selPaint = prefs.getString("cos_sel_paint", "stock") ?: "stock"
        val ownedGlows = (prefs.getStringSet("cos_owned_glows", setOf("none")) ?: setOf("none")).plus("none")
        val selGlow = prefs.getString("cos_sel_glow", "none") ?: "none"
        val ownedFlames = (prefs.getStringSet("cos_owned_flames", setOf("cyan_plasma")) ?: setOf("cyan_plasma")).plus("cyan_plasma")
        val selFlame = prefs.getString("cos_sel_flame", "cyan_plasma") ?: "cyan_plasma"
        val freeClaimed = (prefs.getStringSet("rp_claimed_free", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()
        val vipClaimed = (prefs.getStringSet("rp_claimed_vip", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()

        val savedContractDay = prefs.getLong("live_contract_day", -1L)
        val rawContracts = prefs.getString("live_contracts_csv", null)
        val baseContracts = RashMonetizationCatalog.dailyContractsForDay(todayEpochDay)
        val resolvedContracts = if (savedContractDay == todayEpochDay && !rawContracts.isNullOrBlank()) {
            val entries = rawContracts.split(";").mapNotNull { token ->
                val parts = token.split(":")
                if (parts.size < 3) return@mapNotNull null
                val kind = ContractKind.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
                val prog = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
                val claimed = parts[2] == "1"
                MissionContract(kind, prog, claimed)
            }
            if (entries.size == 3) entries else baseContracts
        } else {
            baseContracts
        }

        return PersistedLiveOps(
            tokens = prefs.getInt("live_tokens", 15).coerceAtLeast(0),
            roadPassXp = prefs.getInt("rp_xp", 0).coerceAtLeast(0),
            roadPassVipUnlocked = prefs.getBoolean("rp_vip", false),
            claimedFreePassTiers = freeClaimed,
            claimedVipPassTiers = vipClaimed,
            vipActive = prefs.getBoolean("live_vip_active", false),
            starterPackPurchased = prefs.getBoolean("live_starter_bought", false),
            rankedRating = prefs.getInt("live_ranked_rp", 0).coerceAtLeast(0),
            selectedPaintId = if (selPaint in ownedPaints) selPaint else "stock",
            ownedPaintIds = ownedPaints,
            selectedUnderglowId = if (selGlow in ownedGlows) selGlow else "none",
            ownedUnderglowIds = ownedGlows,
            selectedNitroFlameId = if (selFlame in ownedFlames) selFlame else "cyan_plasma",
            ownedNitroFlameIds = ownedFlames,
            vanityPlateText = (prefs.getString("cos_plate", "APEX 01") ?: "APEX 01").take(8),
            loginStreakDay = prefs.getInt("live_streak_day", 0).coerceIn(0, 6),
            lastLoginClaimEpochDay = prefs.getLong("live_last_claim_day", -1L),
            dailySupplySpinDay = prefs.getLong("live_spin_day", -1L),
            activeContracts = resolvedContracts,
            contractEpochDay = todayEpochDay,
            dailyFeaturedCompletedDay = prefs.getLong("live_daily_done_day", -1L),
            vipDailyReviveDay = prefs.getLong("live_vip_revive_day", -1L),
            tutorialCompleted = prefs.getBoolean("live_ftue_done", false)
        )
    }

    fun saveLiveOps(state: RashUiState) {
        val contractsCsv = state.activeContracts.joinToString(";") { c ->
            "${c.kind.name}:${c.progress}:${if (c.claimed) 1 else 0}"
        }
        prefs.edit()
            .putInt("live_tokens", state.tokens)
            .putInt("rp_xp", state.roadPassXp)
            .putBoolean("rp_vip", state.roadPassVipUnlocked)
            .putStringSet("rp_claimed_free", state.claimedFreePassTiers.map { it.toString() }.toSet())
            .putStringSet("rp_claimed_vip", state.claimedVipPassTiers.map { it.toString() }.toSet())
            .putBoolean("live_vip_active", state.vipActive)
            .putBoolean("live_starter_bought", state.starterPackPurchased)
            .putInt("live_ranked_rp", state.rankedRating)
            .putString("cos_sel_paint", state.selectedPaintId)
            .putStringSet("cos_owned_paints", state.ownedPaintIds)
            .putString("cos_sel_glow", state.selectedUnderglowId)
            .putStringSet("cos_owned_glows", state.ownedUnderglowIds)
            .putString("cos_sel_flame", state.selectedNitroFlameId)
            .putStringSet("cos_owned_flames", state.ownedNitroFlameIds)
            .putString("cos_plate", state.vanityPlateText)
            .putInt("live_streak_day", state.loginStreakDay)
            .putLong("live_last_claim_day", state.lastLoginClaimEpochDay)
            .putLong("live_spin_day", state.dailySupplySpinDay)
            .putLong("live_contract_day", state.contractEpochDay)
            .putString("live_contracts_csv", contractsCsv)
            .putLong("live_daily_done_day", state.dailyFeaturedCompletedDay)
            .putLong("live_vip_revive_day", state.vipDailyReviveDay)
            .putBoolean("live_ftue_done", state.tutorialCompleted)
            .apply()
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
}
