package com.satishkumardhule.apexrash.rash

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.satishkumardhule.apexrash.game.MusicIntensity
import com.satishkumardhule.apexrash.game.RashMusicEngine
import com.satishkumardhule.apexrash.game.SoundEffects
import com.satishkumardhule.apexrash.game.TrackMusicProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

internal fun Float.safeClamp(minV: Float, maxV: Float): Float {
    val v = if (isFinite()) this else minV
    val lo = if (minV.isFinite()) minV else Float.NEGATIVE_INFINITY
    val hi = if (maxV.isFinite()) maxV else Float.POSITIVE_INFINITY
    return when {
        lo > hi -> lo
        v < lo -> lo
        v > hi -> hi
        else -> v
    }
}

/** Returns true when the relative position segment intersects the collision rectangle. */
internal fun sweptCollision(
    prevPlayerX: Float,
    nextPlayerX: Float,
    prevObjectX: Float,
    nextObjectX: Float,
    prevRelativeZ: Float,
    nextRelativeZ: Float,
    halfWidth: Float,
    halfDepth: Float
): Boolean {
    val x0 = (prevPlayerX - prevObjectX).safeClamp(-10_000f, 10_000f)
    val x1 = (nextPlayerX - nextObjectX).safeClamp(-10_000f, 10_000f)
    val z0 = prevRelativeZ.safeClamp(-10_000f, 10_000f)
    val z1 = nextRelativeZ.safeClamp(-10_000f, 10_000f)
    val width = halfWidth.safeClamp(0f, 10_000f)
    val depth = halfDepth.safeClamp(0f, 10_000f)
    var enter = 0f
    var exit = 1f

    fun clip(start: Float, delta: Float, minValue: Float, maxValue: Float): Boolean {
        if (abs(delta) < 0.000001f) return start in minValue..maxValue
        val t0 = (minValue - start) / delta
        val t1 = (maxValue - start) / delta
        enter = max(enter, min(t0, t1))
        exit = min(exit, max(t0, t1))
        return enter <= exit
    }

    return clip(x0, x1 - x0, -width, width) && clip(z0, z1 - z0, -depth, depth)
}

internal fun sweptMinAbsX(prevPlayerX: Float, nextPlayerX: Float, prevObjectX: Float, nextObjectX: Float): Float {
    val start = (prevPlayerX - prevObjectX).safeClamp(-10_000f, 10_000f)
    val end = (nextPlayerX - nextObjectX).safeClamp(-10_000f, 10_000f)
    val t = if (abs(end - start) < 0.000001f) 0f else (-start / (end - start)).safeClamp(0f, 1f)
    return abs(start + (end - start) * t)
}

internal fun isCurrentRaceSession(expectedEpoch: Long, currentEpoch: Long): Boolean =
    expectedEpoch == currentEpoch

internal fun raceTrafficSeed(raceEpoch: Long, trackIndex: Int): Int =
    (raceEpoch xor (trackIndex.toLong() * 0x9E3779B9L)).toInt()

class RashViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
    private val sfx = SoundEffects(application.applicationContext)
    private val music = RashMusicEngine(application.applicationContext)

    private val _state = MutableStateFlow(RashUiState())
    val state: StateFlow<RashUiState> = _state.asStateFlow()
    private val appPausedFlow = MutableStateFlow(false)

    private val simulationLock = Any()
    @Volatile private var raceEpoch = 0L
    private var trafficRandom: Random = Random(0)
    private var loopJob: Job? = null
    private var nextFxId = 1L
    private var nextTrafficId = 1
    private var hitStopTimer = 0f
    private var bannerTimer = 0f
    private var steerInput = 0f          // -1..1 from drag
    private var draggingSteer = false
    private var nitroHeld = false
    private var brakeHeld = false
    private var sirenChirpTimer = 0f
    private var trafficSpawnAccum = 0f
    private var raceActorsDisabledForTest = false
    private var trafficOncomingStreak = 0
    private var trafficSameWayStreak = 0
    private var finishFlag = false
    private var raceResultHandled = false

    private var simRivals = mutableListOf<RivalRider>()
    private var simTraffic = mutableListOf<TrafficCar>()
    private var simHazards = mutableListOf<RoadHazard>()
    private var simPickups = mutableListOf<NitroPickup>()
    private var simTracers = mutableListOf<BulletTracer>()
    private var simSparks = mutableListOf<RashSpark>()
    private var simPopups = mutableListOf<RashPopup>()
    private var nextPickupId = 1
    private var pickupSpawnAccum = 0f
    private var activeCoincidence: CoincidenceEvent? = null
    private var coincidenceCooldown = 10.5f
    private var oddsMultiplier = 1.0f
    private var gunshotCooldown = 5.5f
    private var gunfireAlertTimer = 0f
    private var muzzleFlashAlpha = 0f
    private var muzzleFlashX = 0.5f
    private var muzzleFlashY = 0.5f
    @Volatile private var sparksDirty = false
    @Volatile private var popupsDirty = false
    private var simSegments: List<TrackSegment> = emptyList()
    private var curTrack: RashTrack = RashCatalog.tracks.first()
    private var cachedBike: RashBikeSpec = RashCatalog.bikeById(0)
    private var cachedOp: RashOperatorSpec = RashCatalog.operatorById(0)
    private val garageProfile by lazy { TrackMusicProfiles.garageProfile() }
    private var cachedTrackMusicIdx = -1
    private var cachedTrackMusic: com.satishkumardhule.apexrash.game.TrackMusicProfile? = null
    private var leanVel = 0f
    private var lateralVel = 0f
    private var prevRoadSlope = 0f
    private var suspOffset = 0f
    private var suspVel = 0f
    private var wobbleAmp = 0f
    private var prevDrafting = false
    private var hornCooldown = 0f
    private var lastCountdownSec = -1
    private var countdownTimer = 0f
    private var waterSplashTimer = 0f
    private var lightningFlash = 0f
    private var lightningCooldown = 6f
    private var speedTrapsHit = 0
    private var slowMoTimer = 0f
    private var invulnTimer = 0f
    private var steerBtnInput = 0f
    private var joystickActive = false
    private var joystickInputX = 0f
    private var joystickInputY = 0f
    private var joystickBraking = false
    private var tiltRawDeg = 0f
    private var controlsReturnOverlay: RashOverlay = RashOverlay.None
    private var settingsReturnOverlay: RashOverlay = RashOverlay.None
    private var prevHeatStars = 0
    private var radioCallout: String? = null
    private var radioTimer = 0f
    private var simForks: List<RouteForkZone> = emptyList()
    private var activeBranch: RouteBranch = RouteBranch.MAIN
    private var activeForkIndex: Int = -1
    private var lastForkCommittedIdx: Int = -1
    private var shortcutsTaken: Int = 0
    private var raceTopSpeedMph: Int = 0
    private var raceHitsLanded: Int = 0
    private var raceCopsHit: Int = 0
    private var raceSignalsJumped: Int = 0
    private var racePenaltyPoints: Int = 0
    private var raceEntryFeePaid: Int = 0
    private var raceIsIllegal: Boolean = false

    companion object {
        private val BLOCKING_HAZARDS = setOf(
            RoadHazardKind.LANDSLIDE,
            RoadHazardKind.BARRICADE,
            RoadHazardKind.ROADWORK_ZONE,
            RoadHazardKind.CATTLE
        )
        private val TRAFFIC_PALETTE = listOf(
            Color(0xFFDDE3EB),
            Color(0xFFC43B3B),
            Color(0xFF2B6CB0),
            Color(0xFFE0A32E),
            Color(0xFF3E4C59),
            Color(0xFF2F855A)
        )
        private val GEAR_TOP_FRAC = floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f, 0.86f, 1.04f)

        // Traffic safety and flow caps
        private const val MAX_TRAFFIC = 9
        private const val MAX_ONCOMING_TRAFFIC = 4
        private const val MAX_SAME_WAY_TRAFFIC = 5
        private const val TRAFFIC_MIN_SPACING_M = 42f
        private const val MIN_ONCOMING_AHEAD = 2

        // Countries/regions where free-roaming livestock on roads is realistic
        private val CATTLE_REGIONS = setOf("INDIA", "AFRICA")
        private val CATTLE_COUNTRIES = setOf(
            "INDIA", "TANZANIA", "KENYA", "S. AFRICA", "NAMIBIA", "ETHIOPIA", "NIGERIA",
            "MOROCCO", "EGYPT", "JORDAN", "BOLIVIA", "PERU", "COLOMBIA"
        )
        // Street dog packs: South/SE Asia, parts of Africa, Eastern Europe
        private val DOG_PACK_COUNTRIES = setOf(
            "VIETNAM", "THAILAND", "INDONESIA", "INDIA", "ROMANIA", "TURKEY",
            "NIGERIA", "EGYPT", "MOROCCO", "TANZANIA"
        )
    }

    init {
        loadPersistentData()
        startLoop()
    }

    private fun loadPersistentData() {
        val sound = prefs.getBoolean("sound", true)
        val engineOn = prefs.getBoolean("engine_enabled", true)
        val musicOn = prefs.getBoolean("music_enabled", true)
        val haptics = prefs.getBoolean("haptics", true)
        val sfxVol = prefs.getFloat("sfx_volume", 0.85f).coerceIn(0f, 1f)
        val engineVol = prefs.getFloat("engine_volume", 0.80f).coerceIn(0f, 1f)
        val musicVol = prefs.getFloat("music_volume", 0.72f).coerceIn(0f, 1f)
        val hapticInt = prefs.getFloat("haptic_intensity", 0.85f).coerceIn(0f, 1f)
        val calmMode = prefs.getBoolean("calm_mode", false)
        val graphicsQualityName = prefs.getString("graphics_quality", RashGraphicsQuality.AUTO.name)
        val graphicsQuality = RashGraphicsQuality.entries.firstOrNull { it.name == graphicsQualityName }
            ?: RashGraphicsQuality.AUTO
        val difficultyName = prefs.getString("difficulty", RashDifficulty.STREET.name)
        val difficulty = RashDifficulty.entries.firstOrNull { it.name == difficultyName }
            ?: RashDifficulty.STREET
        sfx.soundEnabled = sound
        sfx.engineEnabled = engineOn
        sfx.hapticsEnabled = haptics
        sfx.sfxVolume = sfxVol
        sfx.engineVolume = engineVol
        sfx.hapticIntensity = hapticInt
        // Single AudioFocus owner coordinates both Music and SFX/Engine
        music.onAudioFocusStateChanged = { pausedByFocus, duck ->
            sfx.audioFocusPaused = pausedByFocus
            sfx.audioFocusDuckFactor = duck
        }
        val gp = garageProfile
        music.musicEnabled = musicOn
        music.musicVolume = musicVol
        music.setTrack(gp)
        music.intensity = MusicIntensity.MENU
        music.start()

        val winStreak = prefs.getInt("win_streak", 0).coerceAtLeast(0)
        val dayKey = currentDayKey()
        val storedDay = prefs.getInt("bounty_day", -1)
        val bountySpec = dailyBountyForDay(dayKey)
        val bountyProg = if (storedDay == dayKey) prefs.getInt("bounty_prog", 0) else 0
        val bountyDone = if (storedDay == dayKey) prefs.getBoolean("bounty_done", false) else false
        if (storedDay != dayKey) {
            prefs.edit()
                .putInt("bounty_day", dayKey)
                .putInt("bounty_prog", 0)
                .putBoolean("bounty_done", false)
                .apply()
        }

        val cash = prefs.getInt("cash", 400)
        val totalTakedowns = prefs.getInt("total_takedowns", 0)
        val topSpeedEver = prefs.getInt("top_speed_ever", 0)
        val bikeId = prefs.getInt("bike_id", 0)
        val ownedBikesRaw = prefs.getStringSet("owned_bikes", setOf("0")) ?: setOf("0")
        val ownedBikes = ownedBikesRaw.mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(0) }
        val opId = prefs.getInt("operator_id", 0)
        val ownedOpsRaw = prefs.getStringSet("owned_operators", setOf("0")) ?: setOf("0")
        val ownedOps = ownedOpsRaw.mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(0) }
        val weaponName = prefs.getString("weapon", RashWeapon.FISTS.name) ?: RashWeapon.FISTS.name
        val weapon = RashWeapon.entries.firstOrNull { it.name == weaponName } ?: RashWeapon.FISTS
        val ownedWeaponsRaw = prefs.getStringSet("owned_weapons", setOf(RashWeapon.FISTS.name)) ?: setOf(RashWeapon.FISTS.name)
        val ownedWeapons = ownedWeaponsRaw.mapNotNull { n -> RashWeapon.entries.firstOrNull { it.name == n } }.toSet()
            .plus(RashWeapon.FISTS)

        val engineLvl = prefs.getInt("engine_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)
        val armorLvl = prefs.getInt("armor_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)
        val nitroLvl = prefs.getInt("nitro_lvl", 0).coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)

        val records = loadTrackRecords()
        curTrack = RashCatalog.tracks[0]
        simSegments = RashCatalog.buildSegments(curTrack)
        simForks = RashCatalog.buildForks(curTrack)
        val controlConfig = loadControlConfig()
        val riderProfile = loadRiderProfile(records)

        _state.update {
            it.copy(
                soundEnabled = sound,
                engineEnabled = engineOn,
                musicEnabled = musicOn,
                hapticsEnabled = haptics,
                sfxVolume = sfxVol,
                engineVolume = engineVol,
                musicVolume = musicVol,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' '),
                hapticIntensity = hapticInt,
                calmMode = calmMode,
                graphicsQuality = graphicsQuality,
                difficulty = difficulty,
                winStreak = winStreak,
                dailyBountyTitle = bountySpec.first,
                dailyBountyTarget = bountySpec.second,
                dailyBountyReward = bountySpec.third,
                dailyBountyProgress = bountyProg.coerceIn(0, bountySpec.second),
                dailyBountyDone = bountyDone,
                cash = cash,
                totalTakedowns = totalTakedowns,
                topSpeedEver = topSpeedEver,
                playerBikeId = if (bikeId in ownedBikes) bikeId else 0,
                ownedBikeIds = ownedBikes,
                selectedOperatorId = if (opId in ownedOps) opId else 0,
                ownedOperatorIds = ownedOps,
                equippedWeapon = if (weapon in ownedWeapons) weapon else RashWeapon.FISTS,
                ownedWeapons = ownedWeapons,
                engineLevel = engineLvl,
                armorLevel = armorLvl,
                nitroLevel = nitroLvl,
                trackRecords = records,
                segments = simSegments,
                forks = simForks,
                trackName = curTrack.name,
                trackLength = curTrack.lengthMeters,
                controlConfig = controlConfig,
                riderProfile = riderProfile
            )
        }
    }

    private fun loadRiderProfile(records: Map<Int, TrackRecord>): RashRiderProfile {
        val statusName = prefs.getString("prof_lic_status", RashLicenseStatus.VALID.name)
        val pts = prefs.getInt("prof_lic_pts", 0).coerceAtLeast(0)
        val savedStatus = RashLicenseStatus.entries.firstOrNull { it.name == statusName } ?: RashLicenseStatus.VALID
        val status = RashStoryline.statusForPoints(pts, savedStatus == RashLicenseStatus.CONFISCATED)
        val totalWins = prefs.getInt("prof_wins", 0).coerceAtLeast(0)
        val totalTakedowns = prefs.getInt("total_takedowns", 0).coerceAtLeast(0)
        val unlockedCount = records.values.count { it.unlocked }
        val chapter = RashStoryline.computeChapterNumber(unlockedCount, totalWins, totalTakedowns)
            .coerceAtLeast(prefs.getInt("prof_story_ch", 1))
        val logRaw = prefs.getString("prof_log", "") ?: ""
        val logList = if (logRaw.isBlank()) emptyList() else logRaw.split("||").filter { it.isNotBlank() }.take(10)
        return RashRiderProfile(
            riderName = (prefs.getString("prof_name", "KAI MERCER") ?: "KAI MERCER").take(18),
            licenseNumber = prefs.getString("prof_lic_no", "APX-8492-NY") ?: "APX-8492-NY",
            totalRaces = prefs.getInt("prof_races", 0).coerceAtLeast(0),
            totalWins = totalWins,
            totalPodiums = prefs.getInt("prof_podiums", 0).coerceAtLeast(0),
            totalWrecks = prefs.getInt("prof_wrecks", 0).coerceAtLeast(0),
            totalArrests = prefs.getInt("prof_arrests", 0).coerceAtLeast(0),
            totalHitsLanded = prefs.getInt("prof_hits", 0).coerceAtLeast(0),
            totalNearMisses = prefs.getInt("prof_near_misses", 0).coerceAtLeast(0),
            totalShortcuts = prefs.getInt("prof_shortcuts", 0).coerceAtLeast(0),
            illegalRacesRun = prefs.getInt("prof_illegal_runs", 0).coerceAtLeast(0),
            illegalRacesWon = prefs.getInt("prof_illegal_wins", 0).coerceAtLeast(0),
            totalBailPaid = prefs.getInt("prof_bail_paid", 0).coerceAtLeast(0),
            totalCashEarnedCareer = prefs.getInt("prof_cash_earned", 0).coerceAtLeast(0),
            licensePoints = pts,
            licenseStatus = status,
            storyChapter = chapter,
            recentActivityLog = logList
        )
    }

    private fun persistRiderProfile(p: RashRiderProfile) {
        prefs.edit()
            .putString("prof_name", p.riderName)
            .putString("prof_lic_no", p.licenseNumber)
            .putInt("prof_races", p.totalRaces)
            .putInt("prof_wins", p.totalWins)
            .putInt("prof_podiums", p.totalPodiums)
            .putInt("prof_wrecks", p.totalWrecks)
            .putInt("prof_arrests", p.totalArrests)
            .putInt("prof_hits", p.totalHitsLanded)
            .putInt("prof_near_misses", p.totalNearMisses)
            .putInt("prof_shortcuts", p.totalShortcuts)
            .putInt("prof_illegal_runs", p.illegalRacesRun)
            .putInt("prof_illegal_wins", p.illegalRacesWon)
            .putInt("prof_bail_paid", p.totalBailPaid)
            .putInt("prof_cash_earned", p.totalCashEarnedCareer)
            .putInt("prof_lic_pts", p.licensePoints)
            .putString("prof_lic_status", p.licenseStatus.name)
            .putInt("prof_story_ch", p.storyChapter)
            .putString("prof_log", p.recentActivityLog.take(10).joinToString("||"))
            .apply()
    }

    private fun loadControlConfig(): RashControlConfig {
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

    private fun persistControlConfig(cfg: RashControlConfig) {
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

    private fun currentDayKey(): Int = (System.currentTimeMillis() / 86_400_000L).toInt()

    private fun dailyBountyForDay(dayKey: Int): Triple<String, Int, Int> = when (abs(dayKey) % 3) {
        0 -> Triple("3 TAKEDOWNS", 3, 450)
        1 -> Triple("8 NEAR MISSES", 8, 420)
        else -> Triple("TOP-3 FINISH", 1, 500)
    }

    private fun loadTrackRecords(): Map<Int, TrackRecord> {
        val map = mutableMapOf<Int, TrackRecord>()
        val unlockedOpeners = mutableSetOf<String>()
        for (i in RashCatalog.tracks.indices) {
            val tr = RashCatalog.tracks[i]
            val bestPlace = prefs.getInt("tr_place_$i", 0)
            val bestTime = prefs.getFloat("tr_time_$i", 0f)
            val prevPlace = prefs.getInt("tr_place_${i - 1}", 0)
            val isRegionOpener = unlockedOpeners.add(tr.worldRegion)
            val unlocked = i == 0 || isRegionOpener || (prevPlace in 1..3) || bestPlace > 0
            map[i] = TrackRecord(bestPlace = bestPlace, bestTimeSec = bestTime, unlocked = unlocked)
        }
        return map
    }

    private fun persistEconomy() {
        val s = _state.value
        prefs.edit()
            .putInt("cash", s.cash)
            .putInt("total_takedowns", s.totalTakedowns)
            .putInt("top_speed_ever", s.topSpeedEver)
            .putInt("bike_id", s.playerBikeId)
            .putStringSet("owned_bikes", s.ownedBikeIds.map { it.toString() }.toSet())
            .putInt("operator_id", s.selectedOperatorId)
            .putStringSet("owned_operators", s.ownedOperatorIds.map { it.toString() }.toSet())
            .putString("weapon", s.equippedWeapon.name)
            .putStringSet("owned_weapons", s.ownedWeapons.map { it.name }.toSet())
            .putInt("engine_lvl", s.engineLevel)
            .putInt("armor_lvl", s.armorLevel)
            .putInt("nitro_lvl", s.nitroLevel)
            .apply()
    }

    private fun isRaceLoopActive(s: RashUiState): Boolean =
        s.screen == RashScreen.RACE && s.overlay == RashOverlay.None

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch(Dispatchers.Default) {
            val targetIntervalNs = 16_666_667L // Rock-solid 60.0 FPS interval
            var engineSilenced = false
            while (isActive) {
                if (appPausedFlow.value || !isRaceLoopActive(_state.value)) {
                    if (!engineSilenced) {
                        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
                        engineSilenced = true
                    }
                    combine(_state, appPausedFlow) { st, paused ->
                        !paused && isRaceLoopActive(st)
                    }.first { it }
                    continue
                }
                engineSilenced = false
                var lastNs = System.nanoTime()
                while (isActive && !appPausedFlow.value && isRaceLoopActive(_state.value)) {
                    val frameStartNs = System.nanoTime()
                    val rawDt = ((frameStartNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.033f)
                    lastNs = frameStartNs
                    stepFrame(rawDt)

                    val elapsedNs = System.nanoTime() - frameStartNs
                    val remainingNs = targetIntervalNs - elapsedNs
                    if (remainingNs > 2_000_000L) {
                        delay(remainingNs / 1_000_000L)
                    } else {
                        yield()
                    }
                }
            }
        }
    }

    private fun snapshotSparksIfDirty(): List<RashSpark>? {
        if (!sparksDirty) return null
        sparksDirty = false
        return if (simSparks.isEmpty()) emptyList() else simSparks.toList()
    }

    private fun snapshotPopupsIfDirty(): List<RashPopup>? {
        if (!popupsDirty) return null
        popupsDirty = false
        return if (simPopups.isEmpty()) emptyList() else simPopups.toList()
    }

    private fun stepFrame(realDt: Float) {
        val expectedEpoch = raceEpoch
        synchronized(simulationLock) {
            if (isCurrentRaceSession(expectedEpoch, raceEpoch)) {
                stepFrameLocked(realDt.safeClamp(0.006f, 0.05f), expectedEpoch)
            }
        }
    }

    private fun stepFrameLocked(realDt: Float, expectedEpoch: Long) {
        if (!isCurrentRaceSession(expectedEpoch, raceEpoch)) return
        val s = _state.value
        if (s.screen != RashScreen.RACE || s.overlay != RashOverlay.None) {
            sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
            return
        }

        // Hit-stop punch for heavy melee crits and takedowns
        if (hitStopTimer > 0f) {
            hitStopTimer -= realDt
            updateFx(realDt * 0.35f)
            val sparksSnap = snapshotSparksIfDirty()
            val popupsSnap = snapshotPopupsIfDirty()
            if (!isCurrentRaceSession(expectedEpoch, raceEpoch)) return
            _state.update {
                it.copy(
                    sparks = sparksSnap ?: it.sparks,
                    popups = popupsSnap ?: it.popups,
                    flashAlpha = 0f,
                    shakeAmp = (it.shakeAmp - realDt * 1.8f).coerceAtLeast(0f)
                )
            }
            return
        }

        val inSlowMo = slowMoTimer > 0f
        if (inSlowMo) {
            slowMoTimer = (slowMoTimer - realDt).coerceAtLeast(0f)
        }
        val rawDt = if (inSlowMo && !s.calmMode) realDt * 0.30f else realDt

        if (cachedBike.id != s.playerBikeId) cachedBike = RashCatalog.bikeById(s.playerBikeId)
        if (cachedOp.id != s.selectedOperatorId) cachedOp = RashCatalog.operatorById(s.selectedOperatorId)
        val bike = cachedBike
        val op = cachedOp
        val diff = s.difficulty
        val topSpeed = bike.baseTopSpeed + s.engineLevel * 8.5f + op.speedBonusMph
        val accel = bike.baseAccel + s.engineLevel * 5.2f
        val handling = bike.baseHandling + s.engineLevel * 0.04f
        val nitroDurFactor = bike.baseNitro + s.nitroLevel * 0.14f
        var driftCharge = s.driftCharge

        var playerX = s.playerX.safeClamp(-1.12f, 1.12f)
        val prevPlayerX = playerX
        var playerZ = s.playerZ.safeClamp(0f, curTrack.lengthMeters + 200f)
        val prevPlayerZ = playerZ
        var speed = s.playerSpeed.safeClamp(0f, 320f)
        val countdownWasActive = countdownTimer > 0f
        var lean = s.playerLean
        var hp = s.playerHp
        var nitroFuel = s.nitroFuel
        var crashTimer = s.crashTimer
        var crashSpin = s.crashSpin
        var attackAnim = (s.attackAnim - realDt * (if (inSlowMo) 1.15f else 2.25f)).coerceAtLeast(0f)
        var copHeat = s.copHeat
        var bustMeter = s.bustMeter
        var shakeAmp = (s.shakeAmp - rawDt * (if (crashTimer > 0f) 1.35f else 2.4f)).coerceAtLeast(0f)
        val flashAlpha = 0f
        val flashColor = s.flashColor
        var raceTakedowns = s.raceTakedowns
        var raceNearMisses = s.raceNearMisses
        var raceCash = s.raceCashEarned
        var totalTakedowns = s.totalTakedowns
        var topSpeedEver = s.topSpeedEver
        var raceTime = s.raceTimeSec + rawDt

        if (hornCooldown > 0f) hornCooldown -= rawDt
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - rawDt).coerceAtLeast(0f)
        waterSplashTimer = (waterSplashTimer - rawDt * 1.4f).coerceAtLeast(0f)
        lightningFlash = 0f
        if ((curTrack.biome.weather == RashWeather.RAIN || curTrack.index == 3) && !s.calmMode) {
            lightningCooldown -= rawDt
            if (lightningCooldown <= 0f) {
                lightningCooldown = 16f + Random.nextFloat() * 12f
                sfx.playThunderRumble()
            }
        }

        // 3-2-1-GO launch countdown pulse
        if (countdownTimer > 0f) {
            countdownTimer = (countdownTimer - rawDt).coerceAtLeast(0f)
            val secLeft = when {
                countdownTimer > 1.2f -> 3
                countdownTimer > 0.6f -> 2
                countdownTimer > 0f -> 1
                else -> 0
            }
            if (secLeft != lastCountdownSec) {
                lastCountdownSec = secLeft
                if (secLeft > 0) {
                    sfx.playCountdownBeep(isGo = false)
                } else {
                    sfx.playCountdownBeep(isGo = true)
                    pushBanner("GO! GO! GO!", "${curTrack.name} • ${curTrack.drivingSideInstruction}", curTrack.accent, 1.3f)
                }
            }
        }

        // Event banner timeout
        if (bannerTimer > 0f) {
            bannerTimer -= rawDt
        }
        val activeBanner = if (bannerTimer > 0f) s.eventBanner else null
        val activeBannerSub = if (bannerTimer > 0f) s.eventBannerSub else null

        val segIdx = (playerZ / RashCatalog.segmentLengthMeters).toInt().coerceIn(0, simSegments.lastIndex)
        val segFrac = ((playerZ / RashCatalog.segmentLengthMeters) - segIdx).coerceIn(0f, 1f)
        val prevSegIdx = (segIdx - 1).coerceAtLeast(0)
        val nextSegIdx = (segIdx + 1).coerceAtMost(simSegments.lastIndex)
        val next2SegIdx = (segIdx + 2).coerceAtMost(simSegments.lastIndex)
        val seg = simSegments[segIdx]
        val nextSeg = simSegments[nextSegIdx]
        val next2Seg = simSegments[next2SegIdx]
        val prevSeg = simSegments[prevSegIdx]
        // Smooth interpolated road slope (dy/dz) and vertical crest curvature
        val slopeHere = (nextSeg.elevation - prevSeg.elevation) / (2f * RashCatalog.segmentLengthMeters)
        val slopeAhead = (next2Seg.elevation - seg.elevation) / (2f * RashCatalog.segmentLengthMeters)
        val roadSlope = (slopeHere + (slopeAhead - slopeHere) * segFrac).coerceIn(-0.45f, 0.45f)
        val crestRate = (slopeAhead - slopeHere) / RashCatalog.segmentLengthMeters // negative over hill crests
        prevRoadSlope = roadSlope

        // Multi-path branching fork state, commitment & surface overrides
        val curFork = simForks.firstOrNull { playerZ >= it.startZ && playerZ < it.endZ }
        val upcomingFork = simForks.firstOrNull { playerZ >= (it.startZ - 260f) && playerZ < (it.commitZ + 6f) }
        val aimedBranch = if (playerX < 0f) RouteBranch.LEFT else RouteBranch.RIGHT
        if (curFork == null) {
            if (activeBranch != RouteBranch.MAIN) {
                activeBranch = RouteBranch.MAIN
                activeForkIndex = -1
                emitPopup("MERGED", "MAIN HIGHWAY", Color(0xFF90E0EF))
            }
        } else if (playerZ >= curFork.commitZ && lastForkCommittedIdx != curFork.index) {
            lastForkCommittedIdx = curFork.index
            val chosen = if (playerX < 0f) RouteBranch.LEFT else RouteBranch.RIGHT
            activeBranch = chosen
            activeForkIndex = curFork.index
            val spec = if (chosen == RouteBranch.LEFT) curFork.left else curFork.right
            if (spec.lengthFactor < 0.94f) shortcutsTaken++
            if (spec.shortcutBonusCash > 0) raceCash += spec.shortcutBonusCash
            if (abs(playerX) < 0.14f) {
                playerX = if (chosen == RouteBranch.LEFT) -0.26f else 0.26f
            }
            sfx.playHoldSwap()
            pushBanner(spec.name, spec.perkTag, spec.archetype.accent, 1.35f)
        }
        val activeBranchSpec = if (curFork != null && activeBranch != RouteBranch.MAIN) {
            if (activeBranch == RouteBranch.LEFT) curFork.left else curFork.right
        } else null
        val effInTunnel = seg.inTunnel || (activeBranchSpec?.inTunnel == true)
        val effOnBridge = !effInTunnel && (seg.onBridge || (activeBranchSpec?.onBridge == true))
        val effDirtAmount = (curTrack.dirtAmount + (activeBranchSpec?.extraDirt ?: 0f)).coerceIn(0f, 1f)
        val effTrackGrip = (curTrack.gripMult + (activeBranchSpec?.gripDelta ?: 0f)).coerceIn(0.60f, 1.12f)

        val effectiveBrake = brakeHeld || joystickBraking
        val isNitro = nitroHeld && nitroFuel > 0.04f && crashTimer <= 0f && !effectiveBrake
        val offRoad = abs(playerX) > 1.00f

        var playerY = s.playerY
        var playerVy = s.playerVy
        var pitch = s.pitch
        var gear = s.gear
        var rpm = s.rpm
        var shiftFlash = (s.shiftFlash - rawDt * 4.5f).coerceAtLeast(0f)
        var tireSlip = s.tireSlip
        var isScrapingRail = false
        var drafting = false
        var gripLoad = 0f
        var dragForceG = 0f
        val dirtBonus = if (effDirtAmount > 0.30f) 1f + (bike.offRoadMult - 1f) * effDirtAmount else 1f
        val hydroplanePenalty = if (curTrack.biome.wetAsphalt && !effInTunnel && speed > 135f) {
            (((speed - 135f) / 145f).coerceIn(0f, 1f)) * 0.09f
        } else 0f
        val surfaceGrip = when {
            offRoad -> (0.52f * bike.offRoadMult * effTrackGrip).coerceIn(0.40f, 1.05f)
            curTrack.biome.wetAsphalt && !effInTunnel -> ((0.88f - hydroplanePenalty) * effTrackGrip * dirtBonus).coerceIn(0.56f, 1.05f)
            effOnBridge -> (0.90f * effTrackGrip).coerceAtLeast(0.66f)
            else -> (effTrackGrip * dirtBonus).coerceIn(0.68f, 1.08f)
        }

        // Slipstream aerodynamic wake detection behind traffic cars or rivals!
        if (crashTimer <= 0f && speed > 78f && playerY < 0.25f) {
            drafting = simTraffic.any { t ->
                val dz = t.z - playerZ
                !t.oncoming && dz in 6.5f..36f && abs(t.x - playerX) < 0.24f
            } || simRivals.any { r ->
                val dz = r.z - playerZ
                !r.wrecked && dz in 6.5f..32f && abs(r.x - playerX) < 0.22f
            }
        }

        if (crashTimer > 0f) {
            crashTimer -= rawDt
            crashSpin += rawDt * 4.5f
            if (crashTimer > 0.36f) {
                // Phase 1-2: natural high-friction asphalt/dirt skid down to near rest
                speed = (speed - 115f * rawDt).coerceAtLeast(14f)
            } else {
                // Phase 3-4: bike picked up, smooth clutch-roll launch acceleration back into race
                speed = (speed + 38f * rawDt).coerceAtMost(36f)
            }
            playerX = (playerX * (1f - rawDt * 2.2f)).coerceIn(-1.12f, 1.12f)
            if (playerY > 0f) {
                playerY = (playerY - rawDt * 5.2f).coerceAtLeast(0f)
                playerVy = 0f
            }
            // Grounded slide sparks (on asphalt) or dust clouds (on dirt tracks) while sliding on side
            if (crashTimer in 0.52f..1.16f && Random.nextFloat() < 0.36f) {
                val sparkCol = if (curTrack.dirtAmount > 0.45f) Color(0xFFD8A979) else Color(0xFFFFB74D)
                emitSparks(0.5f + (Random.nextFloat() - 0.5f) * 0.12f, 0.78f, 2, sparkCol)
            }
            lateralVel *= 0.82f
            lean *= 0.82f
            leanVel = 0f
            pitch *= 0.84f
            tireSlip = if (crashTimer > 0.46f) 0.76f else 0.14f
            if (crashTimer <= 0f) {
                crashSpin = 0f
                invulnTimer = 1.65f
                suspVel = -0.85f // subtle saddle-settle compression
                if (hp <= 0) {
                    finishFail("WRECKED", raceCash, expectedEpoch)
                    return
                }
            }
        } else {
            // 1. Real 6-Speed Gearbox & Torque Curve
            val gearMaxMph = topSpeed * GEAR_TOP_FRAC[(gear - 1).coerceIn(0, 5)]
            val prevGearMin = if (gear <= 1) 0f else topSpeed * GEAR_TOP_FRAC[gear - 2] * 0.78f
            rpm = ((speed - prevGearMin) / (gearMaxMph - prevGearMin).coerceAtLeast(18f)).coerceIn(0.18f, 1.0f)

            if (rpm >= 0.96f && gear < 6 && !effectiveBrake && playerY <= 0.05f) {
                gear++
                shiftFlash = 1f
                sfx.playUpshiftPop()
                emitSparks(0.5f, 0.79f, 2, Color(0xFFFFB74D)) // crisp exhaust backfire pop
            } else if (rpm < 0.28f && gear > 1) {
                gear--
            }

            // 2. Real Longitudinal Forces: Engine Torque, Quadratic Aero Drag (v^2), Rolling Resistance, Hill sin(theta) Gravity!
            val vMps = speed * 0.44704f
            val bikeMassKg = bike.massKg.coerceIn(130f, 450f)
            val cdA = when {
                drafting -> 0.22f // 38% slipstream aero wake drag reduction!
                effectiveBrake -> 0.48f // rider sits upright air-braking
                else -> 0.34f      // tucked MotoGP stance
            }
            val aeroDragMps2 = (0.5f * 1.225f * cdA * vMps * vMps) / bikeMassKg
            val rollingMps2 = (if (offRoad) 0.065f else 0.015f) * 9.81f * (if (playerY > 0.05f) 0f else 1f)
            val hillGravityMps2 = -9.81f * (roadSlope / sqrt(1f + roadSlope * roadSlope))
            val dragAndHillMphS = (-aeroDragMps2 - rollingMps2 + hillGravityMps2) / 0.44704f
            dragForceG = (aeroDragMps2 / 9.81f).coerceIn(0f, 1.5f)

            val effectiveTop = when {
                isNitro -> topSpeed + 42f
                drafting -> topSpeed + 18f
                offRoad -> topSpeed * 0.62f
                effectiveBrake -> 0f
                else -> topSpeed
            }
            val torqueMult = (0.72f + 0.52f * (1f - abs(rpm - 0.72f))).coerceIn(0.55f, 1.24f)
            val tractionFactor = if (playerY > 0.08f) 0.12f else surfaceGrip
            val prevSpeed = speed

            if (isNitro) {
                nitroFuel = (nitroFuel - rawDt / (2.5f * nitroDurFactor)).coerceAtLeast(0f)
                speed += ((accel + 78f) * tractionFactor + dragAndHillMphS * 0.28f) * rawDt
            } else {
                // Nitro does NOT auto-refill — players must collect glowing nitro canisters from the road!
                if (effectiveBrake && playerY <= 0.05f) {
                    // Progressive ABS brakes scaled by road surface grip (crisp & controllable!)
                    val brakeForce = 195f * surfaceGrip * bike.brakeMult
                    speed = (speed - brakeForce * rawDt + dragAndHillMphS * 0.40f * rawDt).coerceAtLeast(0f)
                } else if (speed < effectiveTop) {
                    val draftBoost = if (drafting) 18f else 0f
                    val gearPunch = if (shiftFlash > 0.55f) 0.68f else 1.0f
                    val launchBoost = if (speed < 95f) 1.22f else 1.0f
                    val engineDrive = (accel * torqueMult * gearPunch * launchBoost + draftBoost) * tractionFactor
                    speed += (engineDrive + dragAndHillMphS * 0.30f) * rawDt
                } else {
                    // Smooth engine braking + aero drag above peak speed
                    val engineBrake = -15f - (gear - 1) * 2.0f
                    speed += (engineBrake + dragAndHillMphS * 0.55f) * rawDt
                }
            }
            // Hold firmly revving on starting grid until GO!, then launch explosively!
            val launchCap = if (countdownTimer > 0.25f) 10f else (effectiveTop + 14f).coerceAtLeast(speed - 6f)
            speed = speed.coerceIn(0f, launchCap)
            val accelG = ((speed - prevSpeed) / rawDt.coerceAtLeast(0.005f)) / 95f

            // Weight transfer pitch (dynamic wheelie squat on hard accel/nitro, stoppie dive on hard braking!)
            val desiredPitch = (accelG * 1.05f + if (isNitro) 0.52f else if (effectiveBrake && speed > 28f) -0.92f else 0f).coerceIn(-1f, 1f)
            pitch += (desiredPitch - pitch) * min(1f, rawDt * 10.2f)

            // 3. Crest Airtime & Ballistic Suspension Gravity!
            val metersPerSecEst = speed * 0.44704f
            // Centripetal vertical acceleration over convex hill crest: v^2 * kappa vs g = 9.81 m/s^2
            val crestAccel = -(crestRate * metersPerSecEst * metersPerSecEst)
            val isAlpineCrest = curTrack.biome.weather == RashWeather.SNOW || curTrack.name.contains("PASS", ignoreCase = true)
            if (playerY <= 0f && crestAccel > 1.05f && speed > 112f && (seg.elevation > 10f || isAlpineCrest)) {
                playerVy = (((crestAccel - 0.6f) * 0.9f + (speed / 150f) * 1.4f) * bike.jumpMult).coerceIn(2.2f, 6.8f)
                pushBanner("AIRTIME!", "${curTrack.displaySpeed(speed)} ${curTrack.speedUnitLabel} CREST", Color(0xFF62E6FF), 0.75f)
            }
            if (playerY > 0f || playerVy > 0f) {
                playerVy -= 14.5f * bike.gravityMult * rawDt
                playerY += playerVy * rawDt
                if (playerY <= 0f) {
                    val hardLand = abs(playerVy)
                    playerY = 0f
                    playerVy = 0f
                    if (hardLand > 2.0f) {
                        suspVel -= hardLand * 0.45f // compress forks & rear shock on landing!
                        shakeAmp = max(shakeAmp, (hardLand * 0.045f).coerceAtMost(0.18f))
                        pitch = -0.45f
                        emitSparks(0.5f, 0.80f, 6, Color(0xFFFFD54F))
                        sfx.playRashKick()
                    }
                }
            }

            // Smooth suspension spring-damper physics (zero random white-noise chatter!)
            val roadBump = when {
                playerY > 0.05f -> 0f
                offRoad && speed > 40f -> kotlin.math.sin(playerZ * 1.1f) * 0.014f
                seg.onBridge && (playerZ % 20f) < 1.2f -> -0.012f
                else -> 0f
            }
            val suspTarget = roadBump + pitch * 0.018f
            suspVel += ((suspTarget - suspOffset) * 58f - suspVel * 12.5f) * rawDt
            suspOffset = (suspOffset + suspVel * rawDt).coerceIn(-0.08f, 0.08f)

            // 4. Critically Damped Superbike Counter-Steering & Planted High-Speed Grip (ZERO wobble!)
            val ctrl = s.controlConfig
            val tiltAngleNorm = if (ctrl.steerMode == RashSteerMode.TILT) {
                val adj = (tiltRawDeg - ctrl.tiltZeroOffsetDeg) * (if (ctrl.invertTilt) -1f else 1f)
                (adj / 28f).coerceIn(-1f, 1f)
            } else 0f
            val targetSteer = when {
                steerBtnInput != 0f -> steerBtnInput
                joystickActive -> applySteerResponseCurve(joystickInputX, ctrl.steerDeadzone, ctrl.steerSensitivity)
                draggingSteer -> applySteerResponseCurve(steerInput, ctrl.steerDeadzone, ctrl.steerSensitivity)
                ctrl.steerMode == RashSteerMode.TILT -> applySteerResponseCurve(tiltAngleNorm, ctrl.steerDeadzone, ctrl.steerSensitivity)
                else -> 0f
            }
            val speedNorm = (speed / 150f).coerceIn(0f, 1.45f)
            // Trail-braking front-fork weight transfer sharpens turn-in bite while kicking controlled rear slip
            val isTrailBraking = effectiveBrake && abs(targetSteer) > 0.22f && speed > 55f && playerY <= 0.05f
            val trailTurnInMult = if (isTrailBraking) 1.22f else 1.0f
            // Higher speed = silky progressive gyroscopic poise to prevent twitchy 280+ mph crashes
            val gyroScale = (1.16f - speedNorm * 0.28f).coerceIn(0.68f, 1.16f)
            val desiredLean = (targetSteer * (if (isTrailBraking) 0.98f else 0.94f)).coerceIn(-1f, 1f)
            val leanSpring = 54f * handling * gyroScale * trailTurnInMult
            // Critical damping (zeta = 1.0) eliminates rubber-band overshoot completely!
            val leanDamp = 2.0f * sqrt(leanSpring)
            leanVel += ((desiredLean - lean) * leanSpring - leanVel * leanDamp) * rawDt
            lean = (lean + leanVel * rawDt).coerceIn(-1.0f, 1.0f)
            if (targetSteer == 0f && abs(lean) < 0.01f && abs(leanVel) < 0.08f) {
                lean = 0f
                leanVel = 0f
            }

            // Smooth, fair curve centrifugal drift (gentle enough to hold line effortlessly like NFS 6!)
            val centrifugal = seg.curve * 0.13f * speedNorm * speedNorm
            val rawLatDemand = abs(lean) * 0.92f + abs(centrifugal) * 0.90f
            val rawLongDemand = abs(accelG) * 0.65f + (if (effectiveBrake && speed > 60f) 0.58f else 0f)
            gripLoad = (sqrt(rawLatDemand * rawLatDemand + rawLongDemand * rawLongDemand) / surfaceGrip).coerceIn(0f, 1.35f)

            val overLimit = (gripLoad - 0.95f).coerceAtLeast(0f)
            val effectiveGrip = if (playerY > 0.08f) 0.24f else (surfaceGrip * (1f - overLimit * 0.22f)).coerceIn(0.42f, 1.15f)
            val maxLatSpeed = (2.40f + (speed / 220f) * 0.48f) * handling * (if (isTrailBraking) 1.08f else 1f)
            val targetLatVel = (lean * maxLatSpeed - centrifugal * (1f - abs(targetSteer) * 0.35f))
            val latResponse = if (offRoad) 6.5f else if (targetSteer == 0f) 13.8f else 12.2f
            lateralVel += (targetLatVel - lateralVel) * min(1f, rawDt * latResponse * effectiveGrip)
            playerX += lateralVel * rawDt

            // Eliminate harsh handlebar chatter — only subtle tire-limit feedback
            val targetWobble = if (playerY <= 0.05f && overLimit > 0.35f && speed > 120f) (overLimit * 0.18f).coerceAtMost(0.22f) else 0f
            wobbleAmp += (targetWobble - wobbleAmp) * min(1f, rawDt * 6.0f)

            // Combined tire slip ratio rises cleanly as traction circle saturates (extra bite when trail-braking!)
            val trailSlipBonus = if (isTrailBraking) 0.22f else 0f
            val slipDemand = ((gripLoad - 0.62f) * 1.1f + (if (offRoad && speed > 45f) 0.40f else 0f) + abs(lean - desiredLean) * 0.38f + trailSlipBonus).coerceIn(0f, 1f)
            tireSlip += (slipDemand - tireSlip) * min(1f, rawDt * 8.5f)

            // Cyber Drift-Charge: carving high-lean corners builds a speed burst & bonus cash (collect N2O from road!)
            if (playerY <= 0.05f && !offRoad && abs(lean) > 0.64f && speed > 78f && (tireSlip > 0.24f || abs(seg.curve) > 0.45f)) {
                driftCharge = (driftCharge + rawDt * 0.72f).coerceAtMost(1f)
                if (driftCharge >= 1f) {
                    driftCharge = 0f
                    val driftBonus = (30 * oddsMultiplier).toInt()
                    raceCash += driftBonus
                    speed = (speed + 8.5f).coerceAtMost(effectiveTop + 20f)
                    sfx.playSlipstreamPass()
                    emitSparks(0.5f + (if (lean > 0f) 0.06f else -0.06f), 0.78f, 6, Color(0xFFE8741E))
                    emitPopup("DRIFT BURST!", "+$$driftBonus", Color(0xFFE5B23A))
                }
            } else {
                driftCharge = (driftCharge - rawDt * 0.52f).coerceAtLeast(0f)
            }

            // Knee-slider / footpeg metallic sparks when dragging hard past full lean
            if (playerY <= 0.05f && abs(lean) > 0.84f && speed > 92f && Random.nextFloat() < 0.40f) {
                val leanSpark = if (driftCharge > 0.45f) Color(0xFFFFC966) else Color(0xFFFF9A4A)
                emitSparks(0.5f + (if (lean > 0f) 0.045f else -0.045f), 0.78f, 1, leanSpark)
            }

            // Off-road gravel roost
            if (offRoad && playerY <= 0.05f && speed > 60f) {
                shakeAmp = max(shakeAmp, 0.03f)
                if (Random.nextFloat() < 0.45f) {
                    emitSparks(0.5f, 0.79f, 2, Color(0xFFD4A36A))
                }
            }

            // 5. Forgiving Steel W-Beam Guardrail Slide (glides parallel with sparks instead of harsh wall bounce!)
            if (abs(playerX) >= 1.12f) {
                val sideSign = if (playerX > 0f) 1f else -1f
                playerX = sideSign * 1.11f
                if (lateralVel * sideSign > 0f) lateralVel = -sideSign * 0.18f
                speed = (speed * (1f - 0.28f * rawDt)).coerceAtLeast(45f)
                isScrapingRail = true
                shakeAmp = max(shakeAmp, 0.055f)
                emitSparks(0.5f + sideSign * 0.08f, 0.73f, 3, Color(0xFFFFC145))
                if (Random.nextFloat() < 0.14f) sfx.playRashChainClang()
            }
        }

        // Slipstream slingshot pass boost & cash whoosh when pulling out cleanly from a draft!
        if (prevDrafting && !drafting && speed > 102f && crashTimer <= 0f) {
            val slingBonus = (25 * oddsMultiplier).toInt()
            raceCash += slingBonus
            speed = (speed + 7.5f).coerceAtMost(topSpeed + 46f)
            sfx.playSlipstreamPass()
            emitSparks(0.5f, 0.76f, 5, Color(0xFF53A9DB))
            emitPopup("SLINGSHOT!", "+$$slingBonus", Color(0xFF2FB377))
        }
        prevDrafting = drafting

        // Real physical distance advance (scaled cleanly when taking a shorter shortcut branch!)
        val metersPerSec = speed * 0.44704f
        val branchProgressMult = if (activeBranchSpec != null) {
            (1f / activeBranchSpec.lengthFactor.coerceIn(0.75f, 1.10f))
        } else 1.0f
        playerZ = (playerZ + metersPerSec * branchProgressMult * rawDt).safeClamp(0f, curTrack.lengthMeters + 200f)
        if (speed.toInt() > raceTopSpeedMph) raceTopSpeedMph = speed.toInt()
        if (speed.toInt() > topSpeedEver) topSpeedEver = speed.toInt()
        val skyOffset = s.skyOffset - seg.curve * (speed / 160f) * rawDt * 0.72f
        val comboTimer = (s.comboTimer - rawDt).coerceAtLeast(0f)
        val comboCount = if (comboTimer > 0f) s.comboCount else 0

        // Horn warning for oncoming cars or wandering cattle looming directly ahead
        if (hornCooldown <= 0f && crashTimer <= 0f && speed > 65f) {
            val carDanger = simTraffic.any { t ->
                val dz = t.z - playerZ
                (t.branch == RouteBranch.MAIN || t.branch == activeBranch) &&
                    t.oncoming && dz in 12f..46f && abs(t.x - playerX) < 0.28f
            }
            val cattleDanger = simHazards.any { hz ->
                val dz = hz.z - playerZ
                !hz.triggered && hz.kind == RoadHazardKind.CATTLE && dz in 10f..34f && abs(hz.x - playerX) < 0.30f
            }
            if (carDanger || cattleDanger) {
                hornCooldown = 2.2f
                sfx.playHornAlert()
            }
        }

        // Spawn and update traffic with difficulty scaling, readable countdown hold, and bounded density.
        val countdownActive = countdownWasActive
        val maxCars = ((9f * diff.trafficMult).toInt().coerceIn(6, 13)).coerceAtMost(MAX_TRAFFIC)
        val effectiveTrafficDensity = (curTrack.trafficDensity * diff.trafficMult).coerceAtLeast(0.4f)
        val spawnThreshold = (68f / effectiveTrafficDensity).coerceIn(36f, 96f)
        if (!countdownActive && !raceActorsDisabledForTest) {
            trafficSpawnAccum += metersPerSec * rawDt
            if (trafficSpawnAccum >= spawnThreshold) {
                trafficSpawnAccum = if (spawnTraffic(playerZ, diff)) 0f else spawnThreshold * 0.65f
            }
            // Maintain a readable oncoming stream without exceeding difficulty/global traffic caps.
            val oncomingAhead = simTraffic.count { it.oncoming && it.z > playerZ + 20f && it.z < playerZ + 520f }
            if (oncomingAhead < MIN_ONCOMING_AHEAD && simTraffic.size < maxCars) {
                spawnTraffic(playerZ, diff, forceOncoming = true, forceAhead = true)
            }

            val trafficIt = simTraffic.listIterator()
            while (trafficIt.hasNext()) {
                val car = trafficIt.next()
                val prevCarZ = car.z
                val newZ = (car.z + car.speed * 0.44704f * rawDt).safeClamp(playerZ - 100f, playerZ + 650f)
                if (newZ < playerZ - 35f || newZ > playerZ + 540f) {
                    trafficIt.remove()
                    continue
                }
                val carOnSameBranch = car.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || car.branch == activeBranch
                if (!carOnSameBranch) {
                    trafficIt.set(car.copy(z = newZ))
                    continue
                }
                var nearMissed = car.nearMissed
                val dx = abs(playerX - car.x)
                val prevRelDz = prevCarZ - prevPlayerZ
                val newRelDz = newZ - playerZ
                val hitWidth = if (speed > 215f) 0.19f else 0.21f
                val sweptHit = sweptCollision(
                    prevPlayerX, playerX, car.x, car.x, prevRelDz, newRelDz, hitWidth, 3.8f
                )
                if (crashTimer <= 0f && invulnTimer <= 0f && sweptHit) {
                    val tierExtra = ((curTrack.difficultyTier - 1) * 1.5f).toInt()
                    val rawDmg = (if (car.oncoming) 18 else 13) + tierExtra
                    val heavyMitigation = if (bike.massKg >= 300f) 0.82f else 1.0f
                    val dmg = (rawDmg * heavyMitigation * diff.damageMult).toInt().coerceAtLeast(6)
                    hp = (hp - dmg).coerceAtLeast(0)
                    crashTimer = 1.28f
                    shakeAmp = 0.78f
                    if (!s.calmMode) {
                        hitStopTimer = 0.05f
                        slowMoTimer = 0.65f
                    }
                    emitSparks(0.5f + (car.x - playerX) * 0.25f, 0.72f, 22, Color(0xFFFFAA33))
                    sfx.playRashCrash()
                    pushBanner(if (hp <= 0) "BIKE WRECKED!" else "IMPACT!", "-$dmg INTEGRITY", Color(0xFFFF4F42), 0.95f)
                    trafficIt.remove()
                    continue
                }
                val nearMissBand = (newRelDz < -1.5f && newRelDz > -10f) || (prevRelDz < -1.5f && prevRelDz > -10f)
                if (!nearMissed && crashTimer <= 0f && nearMissBand && dx in 0.24f..0.48f && speed > 85f) {
                    nearMissed = true
                    raceNearMisses++
                    val missCash = (25 * oddsMultiplier).toInt()
                    raceCash += missCash
                    nitroFuel = (nitroFuel + 0.13f).coerceAtMost(1f)
                    if (speed > 125f && !s.calmMode && slowMoTimer < 0.12f) {
                        slowMoTimer = 0.20f
                        shakeAmp = max(shakeAmp, 0.12f)
                    }
                    sfx.playRashNearMiss()
                    emitPopup("NEAR MISS", "+$$missCash", Color(0xFF5EE8FF))
                }
                trafficIt.set(car.copy(z = newZ, nearMissed = nearMissed))
            }
        }

        // Update Real-World Road Hazards (Potholes, Cattle, Pedestrians, Landslides, Barricades, Traffic Signals)
        val hazIt = simHazards.listIterator()
        var upcomingHazardLabel: String? = null
        var upcomingHazardDist = Float.MAX_VALUE
        var upcomingHazardColor = Color(0xFFFFB74D)
        while (hazIt.hasNext()) {
            val hz = hazIt.next()
            val prevDz = hz.z - prevPlayerZ
            val dz = hz.z - playerZ
            if (dz < -40f) {
                hazIt.remove()
                continue
            }
            val hzOnSameBranch = hz.branch == RouteBranch.MAIN || hz.branch == activeBranch
            if (!hzOnSameBranch) {
                continue
            }
            // Animate wandering cattle, jaywalking pedestrians & darting dog packs across lanes when close
            var nx = hz.x
            var nvx = hz.vx
            if (dz in 0f..140f && (hz.kind == RoadHazardKind.CATTLE || hz.kind == RoadHazardKind.PEDESTRIAN || hz.kind == RoadHazardKind.DOG_PACK)) {
                nx += nvx * rawDt
                if (nx > 0.92f || nx < -0.92f) {
                    nvx = -nvx
                    nx = nx.coerceIn(-0.92f, 0.92f)
                }
            }
            val nextPhase = (hz.signalPhase + rawDt) % 9.5f
            var triggered = hz.triggered
            val dx = sweptMinAbsX(prevPlayerX, playerX, hz.x, nx)
            val crossedHazard = sweptCollision(
                prevPlayerX, playerX, hz.x, nx, prevDz, dz, 1.05f, 2.6f
            )

            val warnRange = (145f + (speed - 120f).coerceAtLeast(0f) * 0.65f).coerceAtMost(240f)
            if (!triggered && dz in 28f..warnRange && dz < upcomingHazardDist) {
                var candLabel: String? = null
                var candColor = Color(0xFFFFB74D)
                when (hz.kind) {
                    RoadHazardKind.CATTLE -> { candLabel = "HERD"; candColor = Color(0xFFFFB74D) }
                    RoadHazardKind.LANDSLIDE -> { candLabel = "LANDSLIDE"; candColor = Color(0xFFFF8F2B) }
                    RoadHazardKind.STUNT_RAMP -> { candLabel = "STUNT RAMP"; candColor = Color(0xFF4BE3FF) }
                    RoadHazardKind.OIL_SLICK -> { candLabel = "OIL SLICK"; candColor = Color(0xFFA78BFA) }
                    RoadHazardKind.ROADWORK_ZONE -> { candLabel = "ROADWORK"; candColor = Color(0xFFFF9F1C) }
                    RoadHazardKind.BARRICADE -> { candLabel = "BARRICADE"; candColor = Color(0xFFFF4D5E) }
                    RoadHazardKind.DOG_PACK -> { candLabel = "STRAY PACK"; candColor = Color(0xFFFFCA62) }
                    RoadHazardKind.WATER_PUDDLE -> { candLabel = "WATER"; candColor = Color(0xFF5EE8FF) }
                    RoadHazardKind.SPEED_BREAKER -> { candLabel = "BUMP"; candColor = Color(0xFFFFD54F) }
                    RoadHazardKind.TRAFFIC_SIGNAL -> if (nextPhase >= 6.0f) { candLabel = "RED SIGNAL"; candColor = Color(0xFFFF3852) }
                    else -> Unit
                }
                if (candLabel != null) {
                    upcomingHazardDist = dz
                    upcomingHazardLabel = candLabel
                    upcomingHazardColor = candColor
                }
            }

            if (!triggered && crossedHazard) {
                when (hz.kind) {
                    RoadHazardKind.POTHOLE -> {
                        if (dx < 0.15f && playerY < 0.08f && crashTimer <= 0f) {
                            triggered = true
                            suspVel -= 2.4f
                            wobbleAmp = max(wobbleAmp, 0.30f)
                            shakeAmp = max(shakeAmp, 0.16f)
                            speed = (speed * 0.88f).coerceAtLeast(25f)
                            hp = (hp - 5).coerceAtLeast(1)
                            emitSparks(0.5f, 0.82f, 8, Color(0xFFFFD54F))
                            sfx.playRashKick()
                            emitPopup("POTHOLE!", "-5 HP • JOLT", Color(0xFFFFB74D))
                        }
                    }
                    RoadHazardKind.CATTLE -> {
                        if (dx < 0.20f && playerY < 1.15f && crashTimer <= 0f && invulnTimer <= 0f) {
                            triggered = true
                            hp = (hp - 18).coerceAtLeast(0)
                            crashTimer = 1.22f
                            shakeAmp = 0.72f
                            if (!s.calmMode) {
                                hitStopTimer = 0.045f
                                slowMoTimer = 0.60f
                            }
                            sfx.playRashCrash()
                            pushBanner("HERD SWERVE!", "-18 INTEGRITY", Color(0xFFFF4F42), 1.0f)
                        } else if (dx in 0.20f..0.44f && speed > 75f && crashTimer <= 0f) {
                            triggered = true
                            val dodgeCash = (45 * oddsMultiplier).toInt()
                            raceCash += dodgeCash
                            raceNearMisses++
                            sfx.playRashNearMiss()
                            emitPopup("CLOSE CALL!", "HERD +$$dodgeCash", Color(0xFF5EE8FF))
                        }
                    }
                    RoadHazardKind.PEDESTRIAN -> {
                        if (dx < 0.17f && playerY < 1.2f && crashTimer <= 0f && invulnTimer <= 0f) {
                            triggered = true
                            hp = (hp - 15).coerceAtLeast(0)
                            copHeat = (copHeat + 0.55f).coerceAtMost(1.0f)
                            raceSignalsJumped++
                            racePenaltyPoints += 2
                            crashTimer = 1.18f
                            shakeAmp = 0.64f
                            if (!s.calmMode) slowMoTimer = 0.52f
                            sfx.playRashSiren()
                            pushBanner("CROSSWALK HIT!", "POLICE ALERTED! +2 PTS", Color(0xFFFF3852), 1.2f)
                        } else if (dx in 0.17f..0.40f && speed > 70f && crashTimer <= 0f) {
                            triggered = true
                            raceCash += 30
                            emitPopup("DODGED!", "+$30", Color(0xFF62F5A8))
                        }
                    }
                    RoadHazardKind.LANDSLIDE -> {
                        if (dx < 0.24f && playerY < 0.85f && crashTimer <= 0f && invulnTimer <= 0f) {
                            triggered = true
                            hp = (hp - 16).coerceAtLeast(0)
                            crashTimer = 1.20f
                            shakeAmp = 0.76f
                            if (!s.calmMode) {
                                hitStopTimer = 0.045f
                                slowMoTimer = 0.62f
                            }
                            suspVel -= 2.2f
                            emitSparks(0.5f, 0.78f, 20, Color(0xFFD9B07C))
                            sfx.playRashCrash()
                            pushBanner("LANDSLIDE!", "-16 INTEGRITY", Color(0xFFFF8F2B), 1.0f)
                        }
                    }
                    RoadHazardKind.BARRICADE -> {
                        if (dx < 0.28f && playerY < 0.95f && crashTimer <= 0f) {
                            triggered = true
                            hp = (hp - 10).coerceAtLeast(1)
                            copHeat = 1.0f
                            raceSignalsJumped++
                            racePenaltyPoints += 2
                            shakeAmp = max(shakeAmp, 0.20f)
                            speed = (speed * 0.84f).coerceAtLeast(35f)
                            emitSparks(0.5f, 0.76f, 16, Color(0xFFFF3852))
                            sfx.playRashChainClang()
                            sfx.playRashSiren()
                            pushBanner("CHECKPOINT BREACHED!", "PURSUIT ENGAGED • +2 PTS", Color(0xFFFF3852), 1.4f)
                        }
                    }
                    RoadHazardKind.TRAFFIC_SIGNAL -> {
                        // Signal cycle: 0..4.5s GREEN, 4.5..6.0s AMBER, 6.0..9.5s RED
                        val isRed = nextPhase >= 6.0f
                        if (isRed && speed > 55f) {
                            triggered = true
                            copHeat = 1.0f
                            raceSignalsJumped++
                            racePenaltyPoints += 2
                            sfx.playRashSiren()
                            pushBanner("SIGNAL JUMPED!", "+2 LICENSE PTS", Color(0xFFFF3852), 1.3f)
                        } else if (speed > 155f) {
                            triggered = true
                            speedTrapsHit++
                            racePenaltyPoints += 1
                            raceCash += 40
                            sfx.playRadarFlash()
                            emitPopup("SPEED TRAP!", "${curTrack.displaySpeed(speed)} ${curTrack.speedUnitLabel} +1 PT", Color(0xFF7BE8FF))
                        } else if (nextPhase < 4.5f && speed > 70f) {
                            triggered = true
                            raceCash += 30
                            emitPopup("GREEN WAVE!", "+$30", Color(0xFF62F5A8))
                        }
                    }
                    RoadHazardKind.OIL_SLICK -> {
                        if (dx < 0.22f && playerY < 0.08f && crashTimer <= 0f) {
                            triggered = true
                            tireSlip = 1.0f
                            lateralVel += if (playerX >= nx) 0.55f else -0.55f
                            wobbleAmp = max(wobbleAmp, 0.26f)
                            sfx.playTireScreech()
                            emitPopup("OIL SLICK!", "SLIDE!", Color(0xFFA78BFA))
                        }
                    }
                    RoadHazardKind.SPEED_BREAKER -> {
                        if (dx < 0.36f && playerY <= 0.08f && speed > 55f && crashTimer <= 0f) {
                            triggered = true
                            playerVy = max(playerVy, 3.2f)
                            suspVel -= 1.6f
                            sfx.playAirLaunch()
                            emitPopup("BUMP!", "AIRBORNE", Color(0xFFFFD54F))
                        }
                    }
                    RoadHazardKind.WATER_PUDDLE -> {
                        if (dx < 0.28f && playerY < 0.12f && crashTimer <= 0f) {
                            triggered = true
                            waterSplashTimer = 1.0f
                            speed = (speed * 0.94f).coerceAtLeast(28f)
                            sfx.playWaterSplash()
                            emitPopup("SPLASH!", "HYDROPLANE", Color(0xFF5EE8FF))
                        }
                    }
                    RoadHazardKind.ROADWORK_ZONE -> {
                        if (dx < 0.26f && playerY < 0.85f && crashTimer <= 0f) {
                            triggered = true
                            hp = (hp - 8).coerceAtLeast(1)
                            speed = (speed * 0.88f).coerceAtLeast(30f)
                            shakeAmp = max(shakeAmp, 0.16f)
                            emitSparks(0.5f, 0.78f, 10, Color(0xFFFF9F1C))
                            sfx.playRashChainClang()
                            emitPopup("ROADWORK!", "-8 HP", Color(0xFFFF9F1C))
                        } else if (dx in 0.26f..0.46f && speed > 65f && crashTimer <= 0f) {
                            triggered = true
                            raceCash += 35
                            emitPopup("CLEAN PASS!", "ROADWORK +$35", Color(0xFF62F5A8))
                        }
                    }
                    RoadHazardKind.DOG_PACK -> {
                        if (dx < 0.20f && playerY < 0.95f && crashTimer <= 0f) {
                            triggered = true
                            hp = (hp - 12).coerceAtLeast(1)
                            speed = (speed * 0.90f).coerceAtLeast(28f)
                            shakeAmp = max(shakeAmp, 0.18f)
                            sfx.playRashCrash()
                            emitPopup("STRAY PACK!", "-12 HP", Color(0xFFFF6B57))
                        } else if (dx in 0.20f..0.42f && speed > 65f && crashTimer <= 0f) {
                            triggered = true
                            val dodgeCash = (40 * oddsMultiplier).toInt()
                            raceCash += dodgeCash
                            raceNearMisses++
                            sfx.playRashNearMiss()
                            emitPopup("CLOSE CALL!", "PACK +$$dodgeCash", Color(0xFF5EE8FF))
                        }
                    }
                    RoadHazardKind.STUNT_RAMP -> {
                        if (dx < 0.30f && playerY <= 0.18f && crashTimer <= 0f) {
                            triggered = true
                            playerVy = max(playerVy, 5.4f)
                            val stuntCash = (75 * oddsMultiplier).toInt()
                            raceCash += stuntCash
                            if (!s.calmMode) slowMoTimer = 0.42f
                            sfx.playAirLaunch()
                            pushBanner("BIG AIR!", "STUNT RAMP +$$stuntCash", Color(0xFF4BE3FF), 1.0f)
                        }
                    }
                }
            }
            hazIt.set(hz.copy(x = nx, vx = nvx, signalPhase = nextPhase, triggered = triggered))
        }

        // --- 1. Road Nitro Cell Pickups (ONLY source of nitro refill!) ---
        pickupSpawnAccum += metersPerSec * rawDt
        val pickupSpacing = when (diff) {
            RashDifficulty.CHILL -> 125f
            RashDifficulty.STREET -> 150f
            RashDifficulty.OVERDRIVE -> 175f
            RashDifficulty.CYBER -> 195f
            RashDifficulty.NIGHTMARE -> 215f
        }
        if (pickupSpawnAccum >= pickupSpacing && simPickups.size < 8) {
            pickupSpawnAccum = 0f
            spawnNitroPickup(playerZ + 185f + Random.nextFloat() * 145f, diff)
        }
        val pickupIt = simPickups.listIterator()
        while (pickupIt.hasNext()) {
            val pk = pickupIt.next()
            val dz = pk.z - playerZ
            if (dz < -26f) {
                pickupIt.remove()
                continue
            }
            val pkSameBranch = pk.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || pk.branch == activeBranch
            if (!pkSameBranch) continue
            var px = pk.x
            val dx = abs(playerX - px)
            // Subtle magnetic pull as bike approaches closely for super crisp collection feel
            if (dz in 0f..16f && dx < 0.44f && crashTimer <= 0f) {
                px += (playerX - px) * min(1f, rawDt * 8.5f)
            }
            if (!pk.collected && dz in -5.5f..6.5f && abs(playerX - px) < 0.34f && crashTimer <= 0f) {
                val gain = pk.fuelValue
                nitroFuel = (nitroFuel + gain).coerceAtMost(1f)
                val pct = (gain * 100f).toInt()
                val bonusCash = (20 * oddsMultiplier).toInt()
                raceCash += bonusCash
                sfx.playNitroPickup()
                emitSparks(0.5f + (px - playerX) * 0.25f, 0.72f, 12, Color(0xFF53A9DB))
                emitPopup("N₂O +$pct%", "+$$bonusCash", Color(0xFF53A9DB))
                pickupIt.remove()
                continue
            }
            if (px != pk.x) pickupIt.set(pk.copy(x = px))
        }

        // --- 2. Dynamic Highway Dispatch Events (grounded traffic, pursuit & N2O supply) ---
        if (activeCoincidence != null) {
            val ev = activeCoincidence!!
            val left = ev.timeLeft - rawDt
            if (left <= 0f) {
                activeCoincidence = null
                oddsMultiplier = 1.0f
            } else {
                activeCoincidence = ev.copy(timeLeft = left)
                oddsMultiplier = ev.cashMult
            }
        } else if (countdownTimer <= 0f) {
            coincidenceCooldown -= rawDt
            if (coincidenceCooldown <= 0f) {
                coincidenceCooldown = (14f + Random.nextFloat() * 9.0f - diff.tier * 0.6f).coerceAtLeast(10.5f)
                val ev = rollCoincidenceEvent(diff)
                activeCoincidence = ev
                oddsMultiplier = ev.cashMult
                pushBanner(
                    ev.label,
                    "×${String.format(java.util.Locale.US, "%.1f", ev.cashMult)} PAYOUT",
                    ev.accent,
                    1.65f
                )
                when (ev.kind) {
                    CoincidenceKind.TRAFFIC_SURGE -> {
                        repeat(3) { spawnTraffic(playerZ - 140f + it * 70f, diff) }
                        emitPopup("CONGESTION", "WEAVE TRAFFIC", ev.accent)
                    }
                    CoincidenceKind.NITRO_CACHE -> {
                        for (k in 0..2) {
                            spawnNitroPickup(playerZ + 115f + k * 64f, diff)
                        }
                        emitPopup("N₂O SUPPLY", "CANISTERS AHEAD", ev.accent)
                    }
                    CoincidenceKind.COP_AMBUSH -> {
                        copHeat = max(copHeat, 0.68f)
                        radioCallout = "DISPATCH: INTERCEPTORS INBOUND"
                        radioTimer = 3.2f
                        sfx.playRashSiren()
                        for (ci in simRivals.indices) {
                            val cr = simRivals[ci]
                            if (cr.isCop) {
                                simRivals[ci] = cr.copy(
                                    wrecked = false,
                                    hp = cr.maxHp,
                                    wreckTimer = 0f,
                                    z = playerZ + if (ci % 2 == 0) -22f else 28f,
                                    x = if (ci % 2 == 0) -0.58f else 0.58f,
                                    speed = max(speed, 95f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Update gunfire warning & muzzle flash decay
        if (gunfireAlertTimer > 0f) gunfireAlertTimer = (gunfireAlertTimer - rawDt).coerceAtLeast(0f)
        if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - rawDt * 7.5f).coerceAtLeast(0f)

        // Update AI Rivals & Police Interceptors
        var anyCopClose = false
        var latestKillFeedEntry: String? = null
        var copShootingCandidate: RivalRider? = null
        for (i in simRivals.indices) {
            var r = simRivals[i]
            if (r.wrecked) {
                val wt = r.wreckTimer - rawDt
                r = r.copy(
                    z = r.z + max(10f, r.speed * 0.35f) * 0.447f * rawDt,
                    speed = (r.speed - 75f * rawDt).coerceAtLeast(0f),
                    wreckTimer = wt,
                    wreckSpin = r.wreckSpin + rawDt * 14f,
                    hitFlash = (r.hitFlash - rawDt * 3f).coerceAtLeast(0f)
                )
                if (wt <= 0f && (!r.isCop || copHeat >= 0.22f)) {
                    // Respawn rival (or police reinforcement during active heat!) so road stays intense
                    r = r.copy(
                        hp = r.maxHp,
                        wrecked = false,
                        wreckSpin = 0f,
                        speed = max(55f, speed * 0.96f),
                        x = if (Random.nextBoolean()) -0.52f else 0.52f,
                        z = if (r.isCop) playerZ - 95f else max(playerZ - 140f, r.z)
                    )
                }
                simRivals[i] = r
                continue
            }

            // Adaptive AI: when user rides slow, opponents dynamically throttle down to match player speed!
            val dz = r.z - playerZ
            val tierFactor = curTrack.difficultyTier.coerceIn(1, 5) + diff.tier
            val bossBoost = if (r.isBoss) 10f else 0f
            val playerIsSlow = countdownTimer <= 0f && speed < r.baseSpeed * 0.78f
            val adaptiveBase = if (playerIsSlow) {
                val slowFloor = max(34f, speed * (0.94f + (r.id % 3) * 0.05f))
                slowFloor + bossBoost * 0.35f + (if (dz > 55f) -14f else if (dz < -40f) 18f else 2f)
            } else {
                r.baseSpeed + bossBoost + (if (r.id % 2 == 0) 5f else -3f)
            }
            val targetSpeed = when {
                r.isCop -> {
                    if (copHeat >= 0.22f || activeCoincidence?.kind == CoincidenceKind.COP_AMBUSH) {
                        val chaseBase = when {
                            dz < -18f -> speed + 34f * diff.copHeatMult
                            dz > 30f -> speed - 22f
                            else -> speed + 3f * diff.copHeatMult
                        }
                        val minCopSpd = if (speed < 75f) max(30f, speed * 0.92f) else 88f
                        chaseBase.coerceIn(minCopSpd, (topSpeed + 26f) * diff.aiSpeedMult.coerceAtMost(1.25f))
                    } else {
                        // Gentle patrol pacing near player so police presence feels real
                        if (dz > 120f) max(38f, speed * 0.85f) else max(46f, speed * 0.98f)
                    }
                }
                dz > 165f -> min(adaptiveBase, max(36f, speed * (if (tierFactor >= 5) 0.96f else 0.84f)))
                dz < -95f -> max(adaptiveBase * 1.10f, speed * (1.02f + tierFactor * 0.015f))
                else -> adaptiveBase
            }
            val rFork = simForks.firstOrNull { r.z >= it.commitZ && r.z < it.endZ }
            val rBranch = when {
                rFork == null -> RouteBranch.MAIN
                r.branch != RouteBranch.MAIN -> r.branch
                r.isCop && copHeat > 0.25f && curFork?.index == rFork.index -> {
                    if (activeBranch != RouteBranch.MAIN) activeBranch else RouteBranch.RIGHT
                }
                ((r.id + rFork.index + curTrack.index) % 2 == 0) -> RouteBranch.LEFT
                else -> RouteBranch.RIGHT
            }
            val rBranchSpec = if (rFork != null && rBranch != RouteBranch.MAIN) {
                if (rBranch == RouteBranch.LEFT) rFork.left else rFork.right
            } else null
            val rGain = if (rBranchSpec != null) (1f / rBranchSpec.lengthFactor.coerceIn(0.75f, 1.10f)) else 1.0f
            val rSameBranch = rBranch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || rBranch == activeBranch

            val newSpeed = r.speed + (targetSpeed - r.speed) * min(1f, rawDt * (if (tierFactor >= 3) 2.5f else 2.1f))
            var newZ = r.z + newSpeed * 0.44704f * rGain * rawDt

            // Rival lateral steering — cruise on legal side of the road when clear, creep near player when on same branch
            val sameDirSign = if (curTrack.isLeftHandTraffic) -1f else 1f
            var desiredX = if (rSameBranch && abs(dz) < 26f && crashTimer <= 0f) {
                if (r.isCop) playerX + (if (r.x < playerX) -0.34f else 0.34f)
                else playerX + (if (r.id % 2 == 0) -0.40f else 0.40f)
            } else {
                val laneSlot = if (r.id % 2 == 0) 0.28f else 0.64f
                sameDirSign * laneSlot
            }
            desiredX = desiredX.coerceIn(-0.92f, 0.92f)
            var newX = r.x + r.vx * rawDt + (desiredX - r.x) * min(1f, rawDt * 2.6f)
            val newVx = r.vx * (1f - min(1f, rawDt * 6f))
            newX = newX.coerceIn(-1.12f, 1.12f)

            // Rival slammed into traffic on same branch = instant TAKEDOWN!
            val hitTraffic = simTraffic.any { t ->
                (t.branch == RouteBranch.MAIN || t.branch == rBranch) &&
                    abs(t.z - newZ) < 4.5f && abs(t.x - newX) < 0.24f
            }
            if (hitTraffic && abs(dz) < 80f) {
                val bounty = when {
                    r.isBoss -> 250
                    r.isCop -> 160
                    else -> 110
                }
                r = r.copy(hp = 0, wrecked = true, wreckTimer = 3.2f, hitFlash = 1f, branch = rBranch)
                simRivals[i] = r
                if (abs(dz) < 55f) {
                    val multBounty = (bounty * oddsMultiplier).toInt()
                    raceTakedowns++
                    totalTakedowns++
                    raceCash += multBounty
                    if (!s.calmMode) slowMoTimer = 0.56f
                    shakeAmp = 0.22f
                    sfx.playRashTakedown()
                    latestKillFeedEntry = "${op.callsign} WRECKED ${r.name} • TRAFFIC"
                    pushBanner(if (r.isBoss) "BOSS WRECKED!" else "TAKEDOWN!", "${r.name} +$$multBounty", Color(0xFFFFB74D), 1.3f)
                    emitSparks(0.5f + (r.x - playerX) * 0.3f, 0.66f, 20, Color(0xFFFF9800))
                }
                continue
            }

            // Police siren pursuit & BUSTED meter
            var sirenPhase = r.sirenPhase
            if (r.isCop) {
                sirenPhase += rawDt * 9f
                if (rSameBranch && copHeat >= 0.22f && abs(dz) < 18f && abs(newX - playerX) < 0.66f && speed < 155f) {
                    anyCopClose = true
                }
                if (rSameBranch && abs(dz) < 70f && !r.wrecked && copShootingCandidate == null) {
                    copShootingCandidate = r
                }
            }

            // Combat AI telegraph & swing
            var telegraph = r.telegraphTimer
            var cd = (r.attackCooldown - rawDt).coerceAtLeast(0f)
            var swingAnim = (r.swingAnim - rawDt * 4f).coerceAtLeast(0f)
            var swingSide = r.swingSide

            val sweptRivalContact = sweptCollision(
                prevPlayerX, playerX, r.x, newX, r.z - prevPlayerZ, newZ - playerZ, 0.66f, 13f
            )
            if (rSameBranch && crashTimer <= 0f && sweptRivalContact) {
                if (telegraph > 0f) {
                    telegraph -= rawDt
                    if (telegraph <= 0f) {
                        swingAnim = 1f
                        swingSide = if (playerX >= newX) 1 else -1
                        val hitDmg = ((if (r.isCop) 14 else 10) * diff.damageMult).toInt().coerceAtLeast(5)
                        hp = (hp - hitDmg).coerceAtLeast(0)
                        shakeAmp = max(shakeAmp, 0.10f)
                        sfx.playRashPunch()
                        emitSparks(0.5f, 0.72f, 10, Color(0xFFFFC107))
                        if (hp <= 0) {
                            crashTimer = 1.42f
                        }
                    }
                } else if (cd <= 0f && Random.nextFloat() < (if (r.isCop) 0.042f * curTrack.copAggressive.coerceAtLeast(0.6f) * diff.copHeatMult else 0.024f * curTrack.roadRageLevel * diff.copHeatMult)) {
                    telegraph = (if (r.isCop) 0.60f else (0.68f / curTrack.roadRageLevel.coerceIn(0.75f, 1.25f))) / diff.copHeatMult.coerceIn(0.75f, 1.35f)
                    cd = (if (r.isCop) 2.1f else (3.2f / curTrack.roadRageLevel.coerceIn(0.75f, 1.35f))) / diff.copHeatMult.coerceIn(0.75f, 1.40f)
                }
            } else {
                telegraph = 0f
            }

            // Gentle bike-to-bike rubbing sparks (only on same branch!)
            if (rSameBranch && crashTimer <= 0f && sweptCollision(
                    prevPlayerX, playerX, r.x, newX, r.z - prevPlayerZ, newZ - playerZ, 0.30f, 3.6f
                )) {
                val pushDir = if (playerX >= newX) 1f else -1f
                playerX = (playerX + pushDir * 0.08f).coerceIn(-1.12f, 1.12f)
                newX = (newX - pushDir * 0.08f).coerceIn(-1.12f, 1.12f)
                emitSparks(0.5f, 0.72f, 3, Color(0xFFFFD54F))
                shakeAmp = max(shakeAmp, 0.05f)
            }

            simRivals[i] = r.copy(
                x = newX,
                z = newZ,
                vx = newVx,
                speed = newSpeed,
                lean = ((desiredX - r.x) * 1.4f - seg.curve * 0.04f).coerceIn(-1f, 1f),
                hitFlash = (r.hitFlash - rawDt * 4f).coerceAtLeast(0f),
                sirenPhase = sirenPhase,
                telegraphTimer = telegraph,
                attackCooldown = cd,
                swingAnim = swingAnim,
                swingSide = swingSide,
                branch = rBranch
            )
        }

        // --- 3. Rare warning shots strictly during active high-heat police pursuits ---
        val copPursuit = copHeat >= 0.45f || activeCoincidence?.kind == CoincidenceKind.COP_AMBUSH
        if (countdownTimer <= 0f && crashTimer <= 0f && (copPursuit || copShootingCandidate != null)) {
            gunshotCooldown -= rawDt
            if (gunshotCooldown <= 0f) {
                gunshotCooldown = (5.8f + Random.nextFloat() * 4.8f) / diff.copHeatMult.coerceIn(0.85f, 1.35f)
                val fromLeft = if (copShootingCandidate != null) copShootingCandidate.x < playerX else Random.nextBoolean()
                val startX = if (fromLeft) 0.14f + Random.nextFloat() * 0.16f else 0.70f + Random.nextFloat() * 0.16f
                val startY = 0.56f + Random.nextFloat() * 0.14f
                val hitChance = when {
                    s.calmMode -> 0.10f
                    else -> 0.22f * diff.damageMult.coerceAtMost(1.30f)
                }
                val isHit = invulnTimer <= 0f && Random.nextFloat() < hitChance
                val endX = if (isHit) 0.48f + (Random.nextFloat() - 0.5f) * 0.06f else 0.30f + Random.nextFloat() * 0.40f
                val endY = if (isHit) 0.72f + (Random.nextFloat() - 0.5f) * 0.06f else 0.62f + Random.nextFloat() * 0.24f
                val tracerColor = if (Random.nextBoolean()) Color(0xFFFFB84D) else Color(0xFFD9303E)
                simTracers.add(
                    BulletTracer(
                        id = nextFxId++,
                        fromX = startX,
                        fromY = startY,
                        toX = endX,
                        toY = endY,
                        life = 0.24f,
                        maxLife = 0.24f,
                        color = tracerColor,
                        isHit = isHit
                    )
                )
                muzzleFlashAlpha = if (s.calmMode) 0.32f else 0.90f
                muzzleFlashX = startX
                muzzleFlashY = startY
                gunfireAlertTimer = 0.80f
                sfx.playGunshot(isHit)
                if (isHit) {
                    val bulletDmg = ((6 + diff.tier * 2) * (if (bike.massKg >= 300f) 0.8f else 1f)).toInt().coerceIn(5, 15)
                    hp = (hp - bulletDmg).coerceAtLeast(1)
                    shakeAmp = max(shakeAmp, if (s.calmMode) 0.08f else 0.22f)
                    emitSparks(endX, endY, 10, Color(0xFFFFC966))
                    emitPopup("GRAZED!", "-$bulletDmg HP", Color(0xFFD9303E))
                } else {
                    val evadeCash = (35 * oddsMultiplier).toInt()
                    raceCash += evadeCash
                    emitSparks(endX, endY, 5, tracerColor)
                    emitPopup("CLOSE CALL!", "+$$evadeCash", Color(0xFFE5B23A))
                }
            }
        }

        // Update police heat & busted timer (scaled by difficulty)
        if (anyCopClose) {
            bustMeter = (bustMeter + rawDt * 0.24f * diff.copHeatMult).coerceAtMost(1f)
            sirenChirpTimer -= rawDt
            if (sirenChirpTimer <= 0f) {
                sirenChirpTimer = 0.9f
                sfx.playRashSiren()
            }
            if (bustMeter >= 1f) {
                finishFail("BUSTED", raceCash, expectedEpoch)
                return
            }
        } else {
            bustMeter = (bustMeter - rawDt * 0.22f).coerceAtLeast(0f)
            // Dynamic NFS 6 evasion: heat cools gently when breaking away cleanly above 105 mph, faster above 150 mph!
            val coolRate = (when {
                speed > 150f -> 0.085f
                speed > 105f -> 0.042f
                else -> 0.015f
            }) * op.evasionMult / diff.copHeatMult.coerceIn(0.70f, 1.45f)
            copHeat = (copHeat - rawDt * coolRate).coerceAtLeast(0f)
        }

        // NFS 6: Hot Pursuit 2 Heat Escalation, Air Support Chopper & Pursuit Evasion Bounty!
        val curHeatStars = when {
            copHeat >= 0.80f -> 3
            copHeat >= 0.48f -> 2
            copHeat >= 0.22f -> 1
            else -> 0
        }
        if (radioTimer > 0f) {
            radioTimer = (radioTimer - rawDt).coerceAtLeast(0f)
            if (radioTimer <= 0f) radioCallout = null
        }
        if (curHeatStars > prevHeatStars) {
            radioTimer = 3.2f
            radioCallout = when (curHeatStars) {
                1 -> "DISPATCH: SUSPECT ${curTrack.displaySpeed(speed)} ${curTrack.speedUnitLabel}"
                2 -> "UNIT 4: INTERCEPTORS DEPLOYED"
                else -> "AIR SUPPORT: CHOPPER OVERHEAD!"
            }
            if (curHeatStars == 3) sfx.playRashSiren() else sfx.playPoliceRadioBeep(isEvaded = false)
        } else if (curHeatStars == 0 && prevHeatStars > 0) {
            // Classic HP2 EVADED bonus when breaking free from pursuit!
            raceCash += 140
            radioCallout = "PURSUIT EVADED! +$140"
            radioTimer = 2.6f
            sfx.playPoliceRadioBeep(isEvaded = true)
            emitPopup("ESCAPED!", "+$140", Color(0xFF62F5A8))
        }
        prevHeatStars = curHeatStars

        // Scan 80..200m down the highway for sharp blind corners (HP2 curve chevrons)
        var maxCurve = 0f
        for (look in 8..20) {
            val idx = (segIdx + look).coerceAtMost(simSegments.lastIndex)
            val c = simSegments[idx].curve
            if (abs(c) > abs(maxCurve)) maxCurve = c
        }
        val sharpCurveAhead = if (abs(maxCurve) > 3.1f) (maxCurve / 4.2f).coerceIn(-1f, 1f) else 0f
        val chopperSearchX = if (curHeatStars >= 2) kotlin.math.sin(raceTime * 1.25f) * 0.72f else 0f

        // Compute live split distance to the next rival immediately ahead
        var gapToNextM = 0
        var minAheadDz = Float.MAX_VALUE
        for (r in simRivals) {
            if (r.isCop || r.wrecked) continue
            val dz = r.z - playerZ
            if (dz > 2f && dz < minAheadDz) minAheadDz = dz
        }
        if (minAheadDz < 450f) gapToNextM = minAheadDz.toInt()

        // Final 500M tension banner
        if (playerZ > curTrack.lengthMeters - 500f && playerZ < curTrack.lengthMeters - 460f && activeBanner == null) {
            pushBanner("FINAL 500M!", "BURN YOUR NITRO", Color(0xFFFFCE47), 1.4f)
        }

        // Check Finish Line!
        if (!finishFlag && playerZ >= curTrack.lengthMeters) {
            finishFlag = true
            completeRace(raceTime, raceTakedowns, raceNearMisses, raceCash, totalTakedowns, topSpeedEver, expectedEpoch)
            return
        }

        // Compute race position + combat proximity targets
        val racersAhead = simRivals.count { !it.isCop && it.z > playerZ }
        val position = racersAhead + 1
        var closestL: RivalRider? = null
        var closestR: RivalRider? = null
        var bestLDist = Float.MAX_VALUE
        var bestRDist = Float.MAX_VALUE
        for (r in simRivals) {
            if (r.wrecked) continue
            if (r.branch != RouteBranch.MAIN && activeBranch != RouteBranch.MAIN && r.branch != activeBranch) continue
            val dz = r.z - playerZ
            val dx = r.x - playerX
            if (dz in -10f..26f && abs(dx) < s.equippedWeapon.reach + 0.24f) {
                val d = abs(dx) + abs(dz) * 0.04f
                if (dx <= 0f && d < bestLDist) {
                    bestLDist = d
                    closestL = r
                } else if (dx > 0f && d < bestRDist) {
                    bestRDist = d
                    closestR = r
                }
            }
        }

        // Compute directional threat indicators for flanking rivals & chasing police
        var threatLeft = 0f
        var threatRight = 0f
        for (r in simRivals) {
            if (r.wrecked) continue
            if (r.branch != RouteBranch.MAIN && activeBranch != RouteBranch.MAIN && r.branch != activeBranch) continue
            val dz = r.z - playerZ
            val dx = r.x - playerX
            if (dz in -22f..18f && abs(dx) < 0.85f) {
                val proximity = (1f - (abs(dx) / 0.85f)).coerceIn(0f, 1f)
                val boost = when {
                    r.telegraphTimer > 0f -> 1.0f
                    r.isCop && copHeat > 0.25f -> 0.88f
                    else -> 0.55f
                }
                val score = (proximity * boost).coerceIn(0f, 1f)
                if (dx <= 0f && score > threatLeft) threatLeft = score
                if (dx > 0f && score > threatRight) threatRight = score
            }
        }

        // Drive live procedural motorcycle engine note & adaptive track-wise music
        val engineRpm = if (countdownTimer > 0f) (0.34f + (kotlin.math.sin(raceTime * 12f) * 0.12f)).coerceIn(0.22f, 0.55f) else rpm
        preserveNavigableLaneAhead(playerZ)
        sfx.updateEngine(active = true, rpm = engineRpm, gear = gear, nitro = isNitro, inTunnel = effInTunnel, chopper = curHeatStars >= 2)
        val raceProgress = (playerZ / curTrack.lengthMeters.coerceAtLeast(1f)).coerceIn(0f, 1f)
        music.intensity = when {
            raceProgress >= 0.75f -> MusicIntensity.FINAL_STRETCH
            curHeatStars >= 2 || s.isBossRace -> MusicIntensity.PURSUIT
            else -> MusicIntensity.RACE
        }
        music.slowMo = slowMoTimer > 0f

        updateFx(rawDt)
        val sparksSnap = snapshotSparksIfDirty()
        val popupsSnap = snapshotPopupsIfDirty()
        if (!isCurrentRaceSession(expectedEpoch, raceEpoch)) return

        _state.update {
            it.copy(
                playerX = playerX.safeClamp(-1.12f, 1.12f),
                playerZ = playerZ.safeClamp(0f, curTrack.lengthMeters + 200f),
                playerSpeed = speed.safeClamp(0f, 320f),
                playerLean = lean,
                leanDeg = lean * 46f,
                playerY = playerY,
                playerVy = playerVy,
                pitch = pitch,
                gear = gear,
                rpm = rpm,
                shiftFlash = shiftFlash,
                tireSlip = tireSlip,
                drafting = drafting,
                isScrapingRail = isScrapingRail,
                roadSlope = roadSlope,
                suspOffset = suspOffset,
                gripLoad = gripLoad,
                surfaceGrip = surfaceGrip,
                dragForceG = dragForceG,
                inTunnel = effInTunnel,
                onBridge = effOnBridge,
                wobbleAmp = wobbleAmp,
                playerHp = hp,
                nitroFuel = nitroFuel,
                driftCharge = driftCharge,
                isNitroActive = isNitro,
                isBraking = effectiveBrake,
                offRoad = offRoad,
                crashTimer = crashTimer,
                crashSpin = crashSpin,
                attackAnim = attackAnim,
                raceTimeSec = raceTime,
                position = position,
                raceTakedowns = raceTakedowns,
                raceNearMisses = raceNearMisses,
                raceCashEarned = raceCash,
                totalTakedowns = totalTakedowns,
                topSpeedEver = topSpeedEver,
                copHeat = copHeat,
                bustMeter = bustMeter,
                sirenActive = copHeat > 0.25f,
                shakeAmp = shakeAmp,
                flashAlpha = flashAlpha,
                flashColor = flashColor,
                skyOffset = skyOffset,
                comboCount = comboCount,
                comboTimer = comboTimer,
                eventBanner = activeBanner,
                eventBannerSub = activeBannerSub,
                rivals = simRivals.toList(),
                traffic = simTraffic.toList(),
                hazards = simHazards.toList(),
                nitroPickups = simPickups.toList(),
                bulletTracers = simTracers.toList(),
                sparks = sparksSnap ?: it.sparks,
                popups = popupsSnap ?: it.popups,
                closestLeftRival = closestL,
                closestRightRival = closestR,
                activeCoincidence = activeCoincidence,
                oddsMultiplier = oddsMultiplier,
                gunfireAlertTimer = gunfireAlertTimer,
                muzzleFlashAlpha = muzzleFlashAlpha,
                muzzleFlashX = muzzleFlashX,
                muzzleFlashY = muzzleFlashY,
                countdownTimer = countdownTimer,
                threatLeft = threatLeft,
                threatRight = threatRight,
                upcomingHazardLabel = upcomingHazardLabel,
                upcomingHazardDistM = if (upcomingHazardLabel != null) upcomingHazardDist.toInt() else 0,
                upcomingHazardColor = upcomingHazardColor,
                lightningFlash = lightningFlash,
                waterSplashTimer = waterSplashTimer,
                heatStars = curHeatStars,
                speedTrapsHit = speedTrapsHit,
                slowMoTimer = slowMoTimer,
                invulnTimer = invulnTimer,
                steerButtonDir = steerBtnInput,
                joystickDeflectionX = joystickInputX,
                joystickDeflectionY = joystickInputY,
                sharpCurveAhead = sharpCurveAhead,
                chopperSearchX = chopperSearchX,
                radioCallout = radioCallout,
                gapToNextM = gapToNextM,
                pbDeltaSec = if (it.pbTimeSec > 0f && curTrack.lengthMeters > 0f) {
                    val expectedTime = it.pbTimeSec * (playerZ / curTrack.lengthMeters).coerceIn(0f, 1.2f)
                    if (playerZ > 150f) raceTime - expectedTime else null
                } else null,
                killFeed = if (latestKillFeedEntry != null) (listOf(latestKillFeedEntry) + it.killFeed).take(3) else it.killFeed,
                activeBranch = activeBranch,
                activeForkIndex = activeForkIndex,
                upcomingFork = upcomingFork,
                aimedBranch = aimedBranch,
                shortcutsTaken = shortcutsTaken
            )
        }
    }

    private fun updateFx(dt: Float) {
        if (simSparks.isNotEmpty()) {
            val spIt = simSparks.listIterator()
            while (spIt.hasNext()) {
                val sp = spIt.next()
                val life = sp.life - dt * 2.1f
                if (life <= 0f) {
                    spIt.remove()
                } else {
                    spIt.set(
                        sp.copy(
                            x = sp.x + sp.vx * dt,
                            y = sp.y + sp.vy * dt,
                            vy = sp.vy + 1.4f * dt,
                            life = life
                        )
                    )
                }
            }
            sparksDirty = true
        }
        if (simPopups.isNotEmpty()) {
            val popIt = simPopups.listIterator()
            while (popIt.hasNext()) {
                val p = popIt.next()
                val age = p.age + dt * 1.15f
                if (age >= 1f) {
                    popIt.remove()
                } else {
                    popIt.set(p.copy(age = age))
                }
            }
            popupsDirty = true
        }
        if (simTracers.isNotEmpty()) {
            val trIt = simTracers.listIterator()
            while (trIt.hasNext()) {
                val tr = trIt.next()
                val life = tr.life - dt
                if (life <= 0f) {
                    trIt.remove()
                } else {
                    trIt.set(tr.copy(life = life))
                }
            }
        }
    }

    private fun spawnNitroPickup(zPos: Float, diff: RashDifficulty) {
        val safeZ = zPos.coerceAtMost((curTrack.lengthMeters - 65f).coerceAtLeast(100f))
        if (simPickups.any { abs(it.z - safeZ) < 28f }) return
        val fork = simForks.firstOrNull { safeZ >= (it.commitZ + 12f) && safeZ <= (it.endZ - 24f) }
        val branch = if (fork != null) {
            if (activeBranch != RouteBranch.MAIN) activeBranch else if (Random.nextBoolean()) RouteBranch.LEFT else RouteBranch.RIGHT
        } else RouteBranch.MAIN
        val fuelVal = when (diff) {
            RashDifficulty.CHILL -> 0.42f
            RashDifficulty.STREET -> 0.36f
            RashDifficulty.OVERDRIVE -> 0.32f
            RashDifficulty.CYBER -> 0.28f
            RashDifficulty.NIGHTMARE -> 0.25f
        }
        val lanes = floatArrayOf(-0.62f, -0.22f, 0.22f, 0.62f)
        val laneX = lanes[Random.nextInt(lanes.size)]
        simPickups.add(
            NitroPickup(
                id = nextPickupId++,
                x = laneX,
                z = safeZ,
                branch = branch,
                fuelValue = fuelVal
            )
        )
    }

    private fun rollCoincidenceEvent(diff: RashDifficulty): CoincidenceEvent {
        // Weighted probability roll matching each event's advertised oddsPct!
        val pool = CoincidenceKind.entries
        val totalW = pool.sumOf { it.oddsPct }
        var roll = Random.nextInt(totalW)
        var picked = pool.first()
        for (k in pool) {
            roll -= k.oddsPct
            if (roll < 0) {
                picked = k
                break
            }
        }
        val dur = picked.durationSec + (if (diff.tier >= 3 && picked == CoincidenceKind.COP_AMBUSH) 2.0f else 0f)
        return CoincidenceEvent(
            id = nextFxId++,
            kind = picked,
            label = picked.shortLabel,
            oddsPct = picked.oddsPct,
            timeLeft = dur,
            maxTime = dur,
            cashMult = picked.cashMult,
            accent = picked.accent
        )
    }

    private fun emitSparks(x: Float, y: Float, count: Int, color: Color) {
        if (simSparks.size > 60) return
        repeat(count) {
            simSparks.add(
                RashSpark(
                    id = nextFxId++,
                    x = x,
                    y = y,
                    vx = (Random.nextFloat() - 0.5f) * 1.4f,
                    vy = -0.35f - Random.nextFloat() * 0.9f,
                    life = 0.6f + Random.nextFloat() * 0.4f,
                    color = if (Random.nextBoolean()) color else Color(0xFFFFF2B2),
                    size = 3f + Random.nextFloat() * 4.5f
                )
            )
        }
        sparksDirty = true
    }

    private fun emitPopup(text: String, sub: String, color: Color) {
        simPopups.add(RashPopup(nextFxId++, text, sub, color))
        if (simPopups.size > 4) simPopups.removeAt(0)
        popupsDirty = true
    }

    private fun pushBanner(title: String, sub: String, color: Color, sec: Float) {
        bannerTimer = sec
        _state.update {
            it.copy(eventBanner = title, eventBannerSub = sub, eventBannerColor = color)
        }
    }

    private fun spawnTraffic(
        playerZ: Float,
        diff: RashDifficulty = _state.value.difficulty,
        forceOncoming: Boolean = false,
        forceAhead: Boolean = false
    ): Boolean {
        val maxCars = min(MAX_TRAFFIC, (9f * diff.trafficMult).toInt().coerceIn(6, 13))
        if (simTraffic.size >= maxCars) return false
        val oncomingCount = simTraffic.count { it.oncoming }
        val sameWayCount = simTraffic.size - oncomingCount
        if (oncomingCount >= MAX_ONCOMING_TRAFFIC && sameWayCount >= MAX_SAME_WAY_TRAFFIC) return false
        if (forceOncoming && oncomingCount >= MAX_ONCOMING_TRAFFIC) return false
        val spawnZ = if (forceAhead) {
            playerZ + 320f + trafficRandom.nextFloat() * 140f
        } else {
            playerZ + 300f + trafficRandom.nextFloat() * 140f
        }
        val spawnFork = simForks.firstOrNull { spawnZ >= (it.commitZ + 14f) && spawnZ <= (it.endZ - 24f) }
        val spawnBranch = if (spawnFork != null) {
            if (activeBranch != RouteBranch.MAIN && trafficRandom.nextFloat() < 0.72f) activeBranch
            else if (trafficRandom.nextBoolean()) RouteBranch.LEFT else RouteBranch.RIGHT
        } else {
            RouteBranch.MAIN
        }
        // Never spawn an unavoidable traffic wall directly across a hazard on the same branch!
        if (simHazards.any { hz ->
                (hz.branch == RouteBranch.MAIN || hz.branch == spawnBranch) &&
                    abs(hz.z - spawnZ) < 34f &&
                    hz.kind in BLOCKING_HAZARDS
            }
        ) {
            return false
        }
        val maxSameWayStreak = 2
        val maxOncomingStreak = 3
        val oncoming = when {
            forceOncoming -> true
            sameWayCount >= MAX_SAME_WAY_TRAFFIC -> true
            oncomingCount >= MAX_ONCOMING_TRAFFIC -> false
            trafficSameWayStreak >= maxSameWayStreak -> true
            trafficOncomingStreak >= maxOncomingStreak -> false
            else -> trafficRandom.nextFloat() < 0.50f
        }
        // Keep generous spacing from neighboring cars on the same branch and direction.
        if (simTraffic.any { t ->
                t.oncoming == oncoming &&
                    (t.branch == RouteBranch.MAIN || t.branch == spawnBranch) &&
                    abs(t.z - spawnZ) < TRAFFIC_MIN_SPACING_M
            }
        ) {
            return false
        }
        val isLht = curTrack.isLeftHandTraffic
        // LHT (India, Japan, UK, Australia, HK, etc.): drive LEFT (-x), oncoming approaches RIGHT (+x).
        // RHT (USA, Europe, Mainland China, S. America, etc.): drive RIGHT (+x), oncoming approaches LEFT (-x).
        val laneX = if (oncoming) {
            if (isLht) {
                if (trafficRandom.nextBoolean()) 0.24f else 0.64f
            } else {
                if (trafficRandom.nextBoolean()) -0.64f else -0.24f
            }
        } else {
            if (isLht) {
                if (trafficRandom.nextBoolean()) -0.64f else -0.24f
            } else {
                if (trafficRandom.nextBoolean()) 0.24f else 0.64f
            }
        }
        val isUrbanTrack = curTrack.isUrban
        val kind = if (isUrbanTrack && trafficRandom.nextFloat() < 0.48f) {
            if (trafficRandom.nextBoolean()) TrafficKind.TAXI else TrafficKind.POLICE
        } else {
            TrafficKind.entries[trafficRandom.nextInt(TrafficKind.entries.size)]
        }
        val carColor = when (kind) {
            TrafficKind.TAXI -> Color(0xFFF7B71D) // NYC Taxi Yellow
            TrafficKind.POLICE -> Color(0xFF14171E) // Police Cruiser Jet Black
            else -> TRAFFIC_PALETTE[trafficRandom.nextInt(TRAFFIC_PALETTE.size)]
        }
        val candidate = TrafficCar(
            id = nextTrafficId,
            x = laneX,
            z = spawnZ,
            speed = if (oncoming) -(44f + trafficRandom.nextFloat() * 18f) else (48f + trafficRandom.nextFloat() * 22f),
            oncoming = oncoming,
            kind = kind,
            color = carColor,
            branch = spawnBranch
        )
        if (!canAddLaneObstacle(laneObstacleForTraffic(candidate))) return false
        if (oncoming) {
            trafficOncomingStreak++
            trafficSameWayStreak = 0
        } else {
            trafficSameWayStreak++
            trafficOncomingStreak = 0
        }
        nextTrafficId++
        simTraffic.add(candidate)
        return true
    }

    private fun currentLaneObstacles(): List<LaneObstacle> = buildList {
        simTraffic.forEach { add(laneObstacleForTraffic(it)) }
        simHazards.asSequence().filterNot { it.triggered }.mapNotNullTo(this, ::laneObstacleForHazard)
    }

    private fun canAddLaneObstacle(candidate: LaneObstacle): Boolean {
        val startZ = candidate.z - 11f
        val endZ = candidate.z + 11f
        val routes = laneRoutesForWindow(startZ, endZ, simForks, RouteBranch.MAIN)
        return hasNavigableLane(currentLaneObstacles() + candidate, startZ, endZ, routes)
    }

    /** Repairs a temporarily converged obstacle wall before the frame becomes visible. */
    private fun preserveNavigableLaneAhead(playerZ: Float) {
        val startZ = playerZ + 12f
        val endZ = playerZ + 34f
        val routes = laneRoutesForWindow(startZ, endZ, simForks, activeBranch)
        while (true) {
            val obstacles = currentLaneObstacles()
            if (hasNavigableLane(obstacles, startZ, endZ, routes)) return

            val leastBlockedLane = routes.flatMap { route ->
                RASH_LANE_CENTERS.map { lane ->
                    route to obstacles.filter { obstacle ->
                        obstacle.z in startZ..endZ &&
                            (obstacle.branch == RouteBranch.MAIN || obstacle.branch == route) &&
                            abs(obstacle.x - lane) <= obstacle.clearance + 0.04f
                    }
                }
            }.minByOrNull { it.second.size } ?: return
            val obstacleToRemove = leastBlockedLane.second.firstOrNull() ?: return
            when (obstacleToRemove.source) {
                LaneObstacleSource.TRAFFIC -> simTraffic.removeAll { it.id == obstacleToRemove.id }
                LaneObstacleSource.HAZARD -> simHazards.removeAll { it.id == obstacleToRemove.id }
            }
        }
    }

    private fun completeRace(
        raceTime: Float,
        takedowns: Int,
        nearMisses: Int,
        combatCash: Int,
        totalTakedowns: Int,
        topSpeedEver: Int,
        expectedEpoch: Long = raceEpoch
    ) {
        if (!isCurrentRaceSession(expectedEpoch, raceEpoch) || raceResultHandled) return
        raceResultHandled = true
        val racersAhead = simRivals.count { !it.isCop && it.z > curTrack.lengthMeters }
        val place = (racersAhead + 1).coerceIn(1, curTrack.rivalCount + 1)
        val op = RashCatalog.operatorById(_state.value.selectedOperatorId)
        val effectiveFirst = RashCatalog.effectivePrize(curTrack)
        val basePrize = when (place) {
            1 -> effectiveFirst
            2 -> (effectiveFirst * 0.65f).toInt()
            3 -> (effectiveFirst * 0.42f).toInt()
            else -> (effectiveFirst * 0.18f).toInt()
        }
        val prevStreak = _state.value.winStreak
        val nextStreak = if (place in 1..3) prevStreak + 1 else 0
        val streakBonus = if (place in 1..3 && nextStreak >= 2) (nextStreak.coerceAtMost(5) * 40) else 0
        val bossDefeated = RashCatalog.isBossTrack(curTrack.index) && place == 1
        val bossBonus = if (bossDefeated) 250 else 0

        // Update daily bounty progress & reward once per day
        val curS = _state.value
        val dayKey = currentDayKey()
        val bountySpec = dailyBountyForDay(dayKey)
        val bountyDelta = when (abs(dayKey) % 3) {
            0 -> takedowns
            1 -> nearMisses
            else -> if (place in 1..3) 1 else 0
        }
        val wasDone = curS.dailyBountyDone
        val nextProg = (curS.dailyBountyProgress + bountyDelta).coerceAtMost(bountySpec.second)
        val nowDone = wasDone || nextProg >= bountySpec.second
        val bountyBonus = if (!wasDone && nowDone) bountySpec.third else 0

        val prize = (basePrize * op.cashMult * curS.difficulty.payoutMult).toInt() + streakBonus + bossBonus
        val illegalBonus = if (raceIsIllegal) ((prize + combatCash) * 0.35f).toInt() else 0
        val totalEarned = prize + combatCash + bountyBonus + illegalBonus
        val newCash = _state.value.cash + totalEarned
        val prevBestPlace = prefs.getInt("tr_place_${curTrack.index}", 0)
        val prevBestTime = prefs.getFloat("tr_time_${curTrack.index}", 0f)
        val isNewBestTime = prevBestTime == 0f || raceTime < prevBestTime
        val edit = prefs.edit()
        if (prevBestPlace == 0 || place < prevBestPlace) {
            edit.putInt("tr_place_${curTrack.index}", place)
        }
        if (isNewBestTime) {
            edit.putFloat("tr_time_${curTrack.index}", raceTime)
        }
        edit.putInt("win_streak", nextStreak)
            .putInt("bounty_day", dayKey)
            .putInt("bounty_prog", nextProg)
            .putBoolean("bounty_done", nowDone)
            .apply()
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playRashFinish()
        music.intensity = MusicIntensity.MENU
        music.slowMo = false

        val updatedRecords = loadTrackRecords()
        val prevProfile = curS.riderProfile
        val wasConfiscated = prevProfile.licenseStatus == RashLicenseStatus.CONFISCATED
        val nextPoints = prevProfile.licensePoints + racePenaltyPoints
        val nextStatus = RashStoryline.statusForPoints(nextPoints, alreadyConfiscated = wasConfiscated)
        val justConfiscated = !wasConfiscated && nextStatus == RashLicenseStatus.CONFISCATED
        val nextWins = prevProfile.totalWins + if (place == 1) 1 else 0
        val unlockedCount = updatedRecords.values.count { it.unlocked }
        val nextChapter = RashStoryline.computeChapterNumber(unlockedCount, nextWins, totalTakedowns)
            .coerceAtLeast(prevProfile.storyChapter)

        val logLine = buildString {
            append(if (raceIsIllegal) "ILLEGAL " else "RACE ")
            append("P$place • ${curTrack.name} • +$${totalEarned}")
            if (justConfiscated) append(" • LIC CONFISCATED")
        }
        val nextProfile = prevProfile.copy(
            totalRaces = prevProfile.totalRaces + 1,
            totalWins = nextWins,
            totalPodiums = prevProfile.totalPodiums + if (place in 1..3) 1 else 0,
            totalHitsLanded = prevProfile.totalHitsLanded + raceHitsLanded,
            totalNearMisses = prevProfile.totalNearMisses + nearMisses,
            totalShortcuts = prevProfile.totalShortcuts + shortcutsTaken,
            illegalRacesRun = prevProfile.illegalRacesRun + if (raceIsIllegal) 1 else 0,
            illegalRacesWon = prevProfile.illegalRacesWon + if (raceIsIllegal && place in 1..3) 1 else 0,
            totalCashEarnedCareer = prevProfile.totalCashEarnedCareer + totalEarned,
            licensePoints = nextPoints,
            licenseStatus = nextStatus,
            storyChapter = nextChapter,
            recentActivityLog = (listOf(logLine) + prevProfile.recentActivityLog).take(10)
        )
        persistRiderProfile(nextProfile)

        val dispatch = RashStoryline.finishDispatch(
            place = place,
            isIllegal = raceIsIllegal,
            bossDefeated = bossDefeated,
            licenseJustConfiscated = justConfiscated,
            track = curTrack
        )
        val breakdown = RaceStatsBreakdown(
            place = place,
            totalRacers = curTrack.rivalCount + 1,
            durationSec = raceTime,
            topSpeedMph = raceTopSpeedMph.coerceAtLeast(curS.playerSpeed.toInt()),
            hitsLanded = raceHitsLanded,
            takedowns = takedowns,
            nearMisses = nearMisses,
            shortcutsTaken = shortcutsTaken,
            speedTrapsHit = speedTrapsHit,
            copsHit = raceCopsHit,
            signalsJumped = raceSignalsJumped,
            penaltyPointsAdded = racePenaltyPoints,
            entryFeePaid = raceEntryFeePaid,
            bailOrFinePaid = 0,
            illegalBonusCash = illegalBonus,
            wasIllegalRace = raceIsIllegal,
            licenseStatusAfter = nextStatus,
            licensePointsAfter = nextPoints,
            licenseJustConfiscated = justConfiscated,
            storyDispatch = dispatch
        )

        _state.update {
            it.copy(
                cash = newCash,
                totalTakedowns = totalTakedowns,
                topSpeedEver = topSpeedEver,
                winStreak = nextStreak,
                dailyBountyTitle = bountySpec.first,
                dailyBountyTarget = bountySpec.second,
                dailyBountyReward = bountySpec.third,
                dailyBountyProgress = nextProg,
                dailyBountyDone = nowDone,
                trackRecords = updatedRecords,
                riderProfile = nextProfile,
                overlay = RashOverlay.RaceFinish(
                    trackIndex = curTrack.index,
                    trackName = curTrack.name,
                    place = place,
                    totalRacers = curTrack.rivalCount + 1,
                    raceTimeSec = raceTime,
                    takedowns = takedowns,
                    nearMisses = nearMisses,
                    prizeCash = prize + illegalBonus,
                    combatCash = combatCash,
                    totalCashEarned = totalEarned,
                    hasNextTrack = curTrack.index < RashCatalog.tracks.lastIndex && place <= 3,
                    newBestTime = isNewBestTime && prevBestTime > 0f,
                    bossDefeated = bossDefeated,
                    dailyBountyBonus = bountyBonus,
                    stats = breakdown
                )
            )
        }
        persistEconomy()
    }

    private fun finishFail(reason: String, combatCash: Int, expectedEpoch: Long = raceEpoch) {
        if (!isCurrentRaceSession(expectedEpoch, raceEpoch) || raceResultHandled) return
        raceResultHandled = true
        val curS = _state.value
        val prevProfile = curS.riderProfile
        val isBusted = reason == "BUSTED"
        val wasConfiscated = prevProfile.licenseStatus == RashLicenseStatus.CONFISCATED
        val kept = combatCash / 2
        val rawBail = if (isBusted) RashStoryline.bailFineCash(curTrack) else 0
        val availableBeforeBail = (curS.cash + kept).coerceAtLeast(0)
        val actualBail = if (isBusted) min(rawBail, availableBeforeBail) else 0
        val newCash = (availableBeforeBail - actualBail).coerceAtLeast(0)

        val extraBustPoints = if (isBusted) 4 else 0
        val nextPoints = if (isBusted) {
            max(prevProfile.licensePoints + racePenaltyPoints + extraBustPoints, RashStoryline.CONFISCATE_THRESHOLD)
        } else {
            prevProfile.licensePoints + racePenaltyPoints
        }
        val nextStatus = RashStoryline.statusForPoints(nextPoints, alreadyConfiscated = wasConfiscated || isBusted)
        val justConfiscated = !wasConfiscated && nextStatus == RashLicenseStatus.CONFISCATED

        val logLine = if (isBusted) {
            "BUSTED • ${curTrack.name} • -$${actualBail} BAIL • LIC ${nextStatus.badge}"
        } else {
            "WRECKED • ${curTrack.name} • +$${kept} SALVAGE"
        }
        val nextProfile = prevProfile.copy(
            totalRaces = prevProfile.totalRaces + 1,
            totalWrecks = prevProfile.totalWrecks + if (!isBusted) 1 else 0,
            totalArrests = prevProfile.totalArrests + if (isBusted) 1 else 0,
            totalHitsLanded = prevProfile.totalHitsLanded + raceHitsLanded,
            totalNearMisses = prevProfile.totalNearMisses + curS.raceNearMisses,
            totalShortcuts = prevProfile.totalShortcuts + shortcutsTaken,
            illegalRacesRun = prevProfile.illegalRacesRun + if (raceIsIllegal) 1 else 0,
            totalBailPaid = prevProfile.totalBailPaid + actualBail,
            totalCashEarnedCareer = prevProfile.totalCashEarnedCareer + kept,
            licensePoints = nextPoints,
            licenseStatus = nextStatus,
            recentActivityLog = (listOf(logLine) + prevProfile.recentActivityLog).take(10)
        )
        persistRiderProfile(nextProfile)

        val dispatch = RashStoryline.failDispatch(
            reason = reason,
            isIllegal = raceIsIllegal,
            licenseJustConfiscated = justConfiscated,
            track = curTrack
        )
        val breakdown = RaceStatsBreakdown(
            place = 0,
            totalRacers = curTrack.rivalCount + 1,
            durationSec = curS.raceTimeSec,
            topSpeedMph = raceTopSpeedMph.coerceAtLeast(curS.playerSpeed.toInt()),
            hitsLanded = raceHitsLanded,
            takedowns = curS.raceTakedowns,
            nearMisses = curS.raceNearMisses,
            shortcutsTaken = shortcutsTaken,
            speedTrapsHit = speedTrapsHit,
            copsHit = raceCopsHit,
            signalsJumped = raceSignalsJumped,
            penaltyPointsAdded = racePenaltyPoints + extraBustPoints,
            entryFeePaid = raceEntryFeePaid,
            bailOrFinePaid = actualBail,
            illegalBonusCash = 0,
            wasIllegalRace = raceIsIllegal,
            licenseStatusAfter = nextStatus,
            licensePointsAfter = nextPoints,
            licenseJustConfiscated = justConfiscated,
            storyDispatch = dispatch
        )

        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        if (isBusted) sfx.playRashSiren() else sfx.playRashCrash()
        _state.update {
            it.copy(
                cash = newCash,
                riderProfile = nextProfile,
                overlay = RashOverlay.RaceFail(
                    trackName = curTrack.name,
                    reason = reason,
                    progressPct = (it.progress * 100f).toInt().coerceIn(0, 99),
                    takedowns = it.raceTakedowns,
                    cashKept = kept,
                    stats = breakdown
                )
            )
        }
        persistEconomy()
    }

    // --- Player Controls ---

    internal fun applySteerResponseCurve(raw: Float, deadzone: Float, sensitivity: Float): Float {
        val sign = if (raw < 0f) -1f else 1f
        val mag = abs(raw).coerceIn(0f, 1f)
        val dz = deadzone.coerceIn(0f, 0.25f)
        if (mag <= dz) return 0f
        val remapped = ((mag - dz) / (1f - dz).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        // Smooth linear+quadratic expo curve: surgical center precision + sharp outer lock
        val shaped = 0.55f * remapped + 0.45f * remapped * remapped
        return (sign * shaped * sensitivity.coerceIn(0.60f, 1.65f)).coerceIn(-1f, 1f)
    }

    fun onSteerDrag(normalizedOffset: Float) {
        if (!_state.value.controlConfig.roadDragEnabled) return
        draggingSteer = true
        steerInput = normalizedOffset.coerceIn(-1f, 1f)
    }

    fun onSteerDirect(normalizedX: Float) {
        if (!_state.value.controlConfig.roadDragEnabled) return
        draggingSteer = true
        steerInput = normalizedX.coerceIn(-1f, 1f)
    }

    fun setSteerButton(dir: Float) {
        steerBtnInput = dir.coerceIn(-1f, 1f)
    }

    fun onSteerRelease() {
        draggingSteer = false
        steerInput = 0f
    }

    fun onJoystickMove(nx: Float, ny: Float) {
        joystickActive = true
        joystickInputX = nx.coerceIn(-1f, 1f)
        joystickInputY = ny.coerceIn(-1f, 1f)
        val cfg = _state.value.controlConfig
        joystickBraking = cfg.joystickBrakePull && joystickInputY > 0.72f && abs(joystickInputX) < 0.58f
        _state.update {
            it.copy(
                joystickDeflectionX = joystickInputX,
                joystickDeflectionY = joystickInputY,
                isBraking = brakeHeld || joystickBraking
            )
        }
    }

    fun onJoystickRelease() {
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        _state.update {
            it.copy(
                joystickDeflectionX = 0f,
                joystickDeflectionY = 0f,
                isBraking = brakeHeld
            )
        }
    }

    fun onTiltSample(rawRollDeg: Float) {
        tiltRawDeg = rawRollDeg.coerceIn(-65f, 65f)
        _state.update { it.copy(liveTiltDeg = tiltRawDeg) }
    }

    fun calibrateTiltZero() {
        sfx.playDetentTick()
        updateControlConfig { it.copy(tiltZeroOffsetDeg = tiltRawDeg.coerceIn(-35f, 35f)) }
    }

    fun setNitro(active: Boolean) {
        if (active && !nitroHeld && _state.value.nitroFuel > 0.08f && _state.value.crashTimer <= 0f) {
            sfx.playRashNitro()
        }
        nitroHeld = active
    }

    fun setBrake(active: Boolean) {
        brakeHeld = active
    }

    fun performKick() = performAttack(isKick = true)
    fun performStrike() = performAttack(isKick = false)

    private fun performAttack(isKick: Boolean) {
        val attackEpoch = raceEpoch
        synchronized(simulationLock) {
            performAttackLocked(isKick, attackEpoch)
        }
    }

    private fun performAttackLocked(isKick: Boolean, attackEpoch: Long) {
        val s = _state.value
        if (!isCurrentRaceSession(attackEpoch, raceEpoch)) return
        // Gate rapid mashing so every kick/punch plays a complete crisp extension & recoil arc!
        if (s.screen != RashScreen.RACE || s.overlay != RashOverlay.None || s.crashTimer > 0f || s.attackAnim > 0.28f) return

        val weapon = s.equippedWeapon
        val reach = if (isKick) 0.88f else weapon.reach + 0.14f
        // Pick closest rival in range on either side!
        var targetIdx = -1
        var bestScore = Float.MAX_VALUE
        for (i in simRivals.indices) {
            val r = simRivals[i]
            if (r.wrecked) continue
            if (r.branch != RouteBranch.MAIN && activeBranch != RouteBranch.MAIN && r.branch != activeBranch) continue
            val dz = r.z - s.playerZ
            val dx = abs(r.x - s.playerX)
            if (dz in -10f..26f && dx <= reach + 0.18f) {
                val score = dx + abs(dz) * 0.04f
                if (score < bestScore) {
                    bestScore = score
                    targetIdx = i
                }
            }
        }

        val side = if (targetIdx >= 0) {
            if (simRivals[targetIdx].x >= s.playerX) 1 else -1
        } else {
            when {
                steerInput < -0.1f -> -1
                steerInput > 0.1f -> 1
                else -> if (s.attackSide >= 0) -1 else 1
            }
        }

        if (targetIdx >= 0) {
            val r = simRivals[targetIdx]
            val op = RashCatalog.operatorById(s.selectedOperatorId)
            val activeBike = RashCatalog.bikeById(s.playerBikeId)
            val dmg = ((if (isKick) 22 else weapon.damage) * op.meleeMult * (0.85f + activeBike.ramPower * 0.18f)).toInt()
            val knock = (if (isKick) 1.65f else weapon.knockback * 1.35f) * activeBike.ramPower
            val newHp = (r.hp - dmg).coerceAtLeast(0)
            val newVx = r.vx + side * knock
            // Newton's 3rd law recoil kickback against the player bike!
            lateralVel -= side * (if (isKick) 0.48f else 0.25f)
            val copAlert = if (r.isCop) 1.0f else min(1f, s.copHeat + curTrack.copAggressive * 0.38f)
            raceHitsLanded++
            if (r.isCop) {
                raceCopsHit++
                racePenaltyPoints += if (newHp <= 0) 5 else 3
            } else if (newHp <= 0 && s.copHeat > 0.25f) {
                racePenaltyPoints += 1
            }

            when {
                isKick -> sfx.playRashKick()
                weapon == RashWeapon.CHAIN -> sfx.playRashChainClang()
                weapon == RashWeapon.PIPE -> sfx.playRashPipeSmash()
                else -> sfx.playRashPunch()
            }

            emitSparks(0.5f + (r.x - s.playerX) * 0.34f, 0.66f, if (newHp <= 0) 20 else 11, weapon.accent)

            if (newHp <= 0) {
                val bounty = when {
                    r.isBoss -> 250
                    r.isCop -> 160
                    else -> 110
                }
                val nextCombo = if (s.comboTimer > 0f) s.comboCount + 1 else 1
                val comboBonus = if (nextCombo >= 2) (bounty * (nextCombo - 1) * 0.25f).toInt() else 0
                val totalBounty = ((bounty + comboBonus) * oddsMultiplier).toInt()
                simRivals[targetIdx] = r.copy(hp = 0, wrecked = true, wreckTimer = 3.2f, vx = newVx, hitFlash = 1f)
                if (!s.calmMode) {
                    hitStopTimer = 0.055f
                    slowMoTimer = 0.72f
                }
                sfx.playRashTakedown()
                val verb = if (isKick) "BOOT" else weapon.displayName
                val entry = "${op.callsign} KNOCKED ${r.name} • $verb"
                pushBanner(
                    when {
                        r.isBoss -> "BOSS DOWN!"
                        nextCombo >= 2 -> "${nextCombo}× ELIMINATED!"
                        else -> "ELIMINATED!"
                    },
                    "${r.name} +$$totalBounty",
                    if (r.isBoss) Color(0xFFFFD166) else Color(0xFFFFB74D),
                    1.3f
                )
                _state.update {
                    it.copy(
                        attackAnim = 1f,
                        attackSide = side,
                        attackIsKick = isKick,
                        raceTakedowns = it.raceTakedowns + 1,
                        totalTakedowns = it.totalTakedowns + 1,
                        raceCashEarned = it.raceCashEarned + totalBounty,
                        comboCount = nextCombo,
                        comboTimer = 4.5f,
                        copHeat = copAlert,
                        shakeAmp = 0.62f,
                        rivals = simRivals.toList(),
                        sparks = simSparks.toList(),
                        killFeed = (listOf(entry) + it.killFeed).take(3)
                    )
                }
            } else {
                simRivals[targetIdx] = r.copy(hp = newHp, vx = newVx, hitFlash = 1f, telegraphTimer = 0f)
                if (!s.calmMode) {
                    hitStopTimer = 0.026f
                }
                leanVel -= side * (if (isKick) 0.72f else 0.48f)
                emitPopup(if (isKick) "BOOT!" else weapon.displayName, "-$dmg", weapon.accent)
                _state.update {
                    it.copy(
                        attackAnim = 1f,
                        attackSide = side,
                        attackIsKick = isKick,
                        copHeat = copAlert,
                        shakeAmp = 0.18f,
                        rivals = simRivals.toList(),
                        sparks = simSparks.toList(),
                        popups = simPopups.toList()
                    )
                }
            }
        } else {
            // Whiff swing feedback
            if (isKick) sfx.playDetentTick() else sfx.playHoldSwap()
            _state.update { it.copy(attackAnim = 1f, attackSide = side, attackIsKick = isKick) }
        }
    }

    // --- Navigation & Garage Actions ---

    fun startRace(trackIndex: Int = _state.value.selectedTrackIndex) = synchronized(simulationLock) {
        startRaceLocked(trackIndex)
    }

    private fun startRaceLocked(trackIndex: Int) {
        val safeIdx = trackIndex.coerceIn(0, RashCatalog.tracks.lastIndex)
        val targetTrack = RashCatalog.tracks[safeIdx]
        val curS = _state.value
        val record = curS.trackRecords[safeIdx]
        val unlocked = record?.unlocked == true || safeIdx == 0
        if (!unlocked) {
            sfx.playErrorSoft()
            _state.update { it.copy(entryErrorMessage = "TRACK LOCKED: PLACE TOP 3 TO UNLOCK THE NEXT ROUTE") }
            return
        }
        val illegal = curS.riderProfile.licenseStatus == RashLicenseStatus.CONFISCATED
        val entryFee = RashStoryline.entryFeeCash(targetTrack, curS.riderProfile.licenseStatus, curS.cash)
        if (entryFee > 0 && curS.cash < entryFee) {
            sfx.playErrorSoft()
            _state.update {
                it.copy(entryErrorMessage = "ILLEGAL RACE BUY-IN: $$entryFee CASH NEEDED (OR RACE TRACK 1)")
            }
            return
        }
        raceEpoch += 1L
        raceActorsDisabledForTest = false
        trafficRandom = Random(raceTrafficSeed(raceEpoch, safeIdx))
        raceResultHandled = false
        val postEntryCash = (curS.cash - entryFee).coerceAtLeast(0)
        if (entryFee > 0) {
            prefs.edit().putInt("cash", postEntryCash).apply()
        }

        curTrack = targetTrack
        val trackMusic = if (cachedTrackMusicIdx == safeIdx && cachedTrackMusic != null) {
            cachedTrackMusic!!
        } else {
            TrackMusicProfiles.forTrack(targetTrack).also {
                cachedTrackMusicIdx = safeIdx
                cachedTrackMusic = it
            }
        }
        music.setTrack(trackMusic)
        music.intensity = MusicIntensity.RACE
        music.slowMo = false
        music.setPaused(false)
        simSegments = RashCatalog.buildSegments(curTrack)
        simForks = RashCatalog.buildForks(curTrack)
        activeBranch = RouteBranch.MAIN
        activeForkIndex = -1
        lastForkCommittedIdx = -1
        shortcutsTaken = 0
        raceTopSpeedMph = 0
        raceHitsLanded = 0
        raceCopsHit = 0
        raceSignalsJumped = 0
        racePenaltyPoints = 0
        raceEntryFeePaid = entryFee
        raceIsIllegal = illegal
        simRivals.clear()
        simTraffic.clear()
        sirenChirpTimer = 0f
        trafficSpawnAccum = 0f
        val startLht = curTrack.isLeftHandTraffic
        simTraffic.add(
            TrafficCar(
                id = nextTrafficId++,
                x = if (startLht) 0.24f else -0.24f,
                z = 215f,
                speed = -50f,
                oncoming = true,
                kind = if (curTrack.isUrban) TrafficKind.TAXI else TrafficKind.SEDAN,
                color = if (curTrack.isUrban) Color(0xFFF7B71D) else Color(0xFFDDE3EB),
                branch = RouteBranch.MAIN
            )
        )
        simTraffic.add(
            TrafficCar(
                id = nextTrafficId++,
                x = if (startLht) -0.64f else 0.64f,
                z = 185f,
                speed = 50f,
                oncoming = false,
                kind = TrafficKind.MUSCLE,
                color = Color(0xFFC43B3B),
                branch = RouteBranch.MAIN
            )
        )
        simTraffic.add(
            TrafficCar(
                id = nextTrafficId++,
                x = if (startLht) 0.64f else -0.64f,
                z = 345f,
                speed = -52f,
                oncoming = true,
                kind = if (curTrack.isUrban) TrafficKind.POLICE else TrafficKind.PICKUP,
                color = if (curTrack.isUrban) Color(0xFF14171E) else Color(0xFF2B6CB0),
                branch = RouteBranch.MAIN
            )
        )
        trafficOncomingStreak = 1
        trafficSameWayStreak = 0
        simHazards.clear()
        simPickups.clear()
        simTracers.clear()
        simSparks.clear()
        simPopups.clear()
        pickupSpawnAccum = 0f
        activeCoincidence = null
        coincidenceCooldown = 8.5f
        oddsMultiplier = 1.0f
        gunshotCooldown = 5.5f
        gunfireAlertTimer = 0f
        muzzleFlashAlpha = 0f
        sparksDirty = false
        popupsDirty = false
        finishFlag = false
        hitStopTimer = 0f
        bannerTimer = 1.4f
        steerInput = 0f
        draggingSteer = false
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        nitroHeld = false
        brakeHeld = false
        leanVel = 0f
        lateralVel = 0f
        prevRoadSlope = 0f
        suspOffset = 0f
        suspVel = 0f
        wobbleAmp = 0f
        prevDrafting = false
        hornCooldown = 0f
        countdownTimer = 1.8f
        lastCountdownSec = 3
        waterSplashTimer = 0f
        lightningFlash = 0f
        lightningCooldown = 6f
        speedTrapsHit = 0
        slowMoTimer = 0f
        invulnTimer = 0f
        steerBtnInput = 0f
        prevHeatStars = 0
        radioCallout = null
        radioTimer = 0f

        val bike = RashCatalog.bikeById(_state.value.playerBikeId)
        val op = RashCatalog.operatorById(_state.value.selectedOperatorId)
        cachedBike = bike
        cachedOp = op
        val maxHp = bike.baseArmor + _state.value.armorLevel * 22 + op.armorBonus

        // Spawn 7 competitive outlaw rivals tuned for earned Tier 3-5 fights + Regional Boss duels!
        val tier = curTrack.difficultyTier.coerceIn(1, 5)
        val isBossRace = RashCatalog.isBossTrack(safeIdx)
        val bossName = if (isBossRace) RashCatalog.bossNameFor(curTrack.worldRegion) else null
        val prevBestTime = prefs.getFloat("tr_time_$safeIdx", 0f)
        val gridSide = if (curTrack.isLeftHandTraffic) -1f else 1f
        val diff = curS.difficulty
        for (i in 0 until curTrack.rivalCount) {
            val isBoss = isBossRace && i == curTrack.rivalCount - 1
            val lane = gridSide * (if (i % 2 == 0) 0.56f else 0.24f)
            val baseSpd = (128f + tier * 10.6f + i * 3.8f + (if (isBoss) 8f else 0f)) * diff.aiSpeedMult
            val startZ = if (i == 0) 9f else if (i == 1) 14f else 18f + (i - 1) * 24f
            val rivalHp = (((70 + tier * 13) + (if (isBoss) 55 else 0)) * (0.88f + diff.tier * 0.08f)).toInt()
            simRivals.add(
                RivalRider(
                    id = i,
                    name = if (isBoss) bossName!! else RashCatalog.rivalNames[i % RashCatalog.rivalNames.size],
                    bikeColor = if (isBoss) Color(0xFFFFC300) else RashCatalog.rivalBikeColors[i % RashCatalog.rivalBikeColors.size],
                    jacketColor = if (isBoss) Color(0xFF7A0C1B) else RashCatalog.rivalJacketColors[i % RashCatalog.rivalJacketColors.size],
                    x = lane,
                    z = startZ,
                    speed = 0f,
                    baseSpeed = baseSpd,
                    hp = rivalHp,
                    maxHp = rivalHp,
                    isBoss = isBoss
                )
            )
        }
        // Spawn 2 aggressive chasing Police Interceptors flanking both left & right!
        simRivals.add(
            RivalRider(
                id = 98,
                name = "INTERCEPTOR-1",
                bikeColor = Color(0xFF1A1E26),
                jacketColor = Color(0xFF14213D),
                x = -0.68f,
                z = 95f,
                speed = 70f,
                baseSpeed = 144f + tier * 8f,
                hp = 108 + tier * 16,
                maxHp = 108 + tier * 16,
                isCop = true
            )
        )
        simRivals.add(
            RivalRider(
                id = 99,
                name = "INTERCEPTOR-2",
                bikeColor = Color(0xFF121826),
                jacketColor = Color(0xFF1B2B4B),
                x = 0.68f,
                z = 210f,
                speed = 82f,
                baseSpeed = 150f + tier * 8f,
                hp = 116 + tier * 16,
                maxHp = 116 + tier * 16,
                isCop = true
            )
        )

        // Generate authentic regional highway hazards across ALL 56 world circuits (data-driven by RegionVisualPack)!
        val pack = RashRegionPacks.forTrack(curTrack)
        fun sanitizeHazard(kind: RoadHazardKind): RoadHazardKind {
            if (kind == RoadHazardKind.CATTLE || kind == RoadHazardKind.DOG_PACK) {
                if (!pack.allowIndianAssets && kind == RoadHazardKind.CATTLE) return RoadHazardKind.PEDESTRIAN
                if (!pack.wildlifeKinds.contains(kind)) return RoadHazardKind.PEDESTRIAN
            }
            if (kind == RoadHazardKind.TRAFFIC_SIGNAL && !pack.allowRedTrafficSignals) return RoadHazardKind.ROADWORK_ZONE
            return kind
        }
        var hzId = 1
        var hzZ = 130f
        val endZ = curTrack.lengthMeters - 150f
        while (hzZ < endZ) {
            val roll = Random.nextFloat()
            val hasWildlife = curTrack.traits.any {
                it.label.contains("WILDLIFE", true) ||
                    it.label.contains("SHEEP", true) ||
                    it.label.contains("CATTLE", true) ||
                    it.label.contains("HERD", true)
            }
            val hasSpeedTrap = curTrack.traits.any {
                it.label.contains("SPEED TRAP", true) || it.label.contains("NO LIMIT", true) || it.label.contains("SIGNALS", true)
            }
            val canHaveCattle = curTrack.worldRegion in setOf("INDIA", "AFRICA") ||
                curTrack.country in setOf("INDIA", "TANZANIA", "KENYA", "S. AFRICA", "NAMIBIA", "ETHIOPIA", "NIGERIA", "MOROCCO", "EGYPT", "JORDAN", "BOLIVIA", "PERU", "COLOMBIA")
            val canHaveDogPack = curTrack.country in setOf("VIETNAM", "THAILAND", "INDONESIA", "INDIA", "ROMANIA", "TURKEY", "NIGERIA", "EGYPT", "MOROCCO", "TANZANIA") || curTrack.worldRegion == "INDIA"
            val kind = sanitizeHazard(when {
                curTrack.worldRegion == "INDIA" -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.SPEED_BREAKER
                    curTrack.biome.wetAsphalt && roll < 0.28f -> RoadHazardKind.WATER_PUDDLE
                    curTrack.dirtAmount > 0.65f && roll < 0.34f -> RoadHazardKind.POTHOLE
                    roll < 0.30f -> RoadHazardKind.POTHOLE
                    roll < 0.52f -> RoadHazardKind.CATTLE
                    roll < 0.68f -> RoadHazardKind.DOG_PACK
                    roll < 0.80f -> RoadHazardKind.ROADWORK_ZONE
                    roll < 0.90f -> RoadHazardKind.PEDESTRIAN
                    else -> RoadHazardKind.BARRICADE
                }
                hasSpeedTrap && hzId % 5 == 0 -> RoadHazardKind.TRAFFIC_SIGNAL
                hasWildlife && roll < 0.34f -> {
                    val wildlife = pack.wildlifeKinds.filter { it != RoadHazardKind.PEDESTRIAN &&
                        (it != RoadHazardKind.CATTLE || canHaveCattle) &&
                        (it != RoadHazardKind.DOG_PACK || canHaveDogPack) }
                    if (wildlife.isNotEmpty()) wildlife[Random.nextInt(wildlife.size)] else RoadHazardKind.PEDESTRIAN
                }
                curTrack.worldRegion == "AFRICA" -> when {
                    curTrack.isUrban && roll < 0.30f -> RoadHazardKind.TRAFFIC_SIGNAL
                    curTrack.isUrban && roll < 0.56f -> RoadHazardKind.BARRICADE
                    curTrack.isDesert && roll < 0.34f -> RoadHazardKind.LANDSLIDE
                    roll < 0.30f -> RoadHazardKind.POTHOLE
                    !curTrack.isUrban && !curTrack.isDesert && roll < 0.56f && canHaveCattle -> RoadHazardKind.CATTLE
                    canHaveDogPack && roll < 0.68f -> RoadHazardKind.DOG_PACK
                    roll < 0.82f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.STUNT_RAMP
                }
                curTrack.worldRegion == "S.AMER" -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.STUNT_RAMP
                    curTrack.biome.weather == RashWeather.SNOW && roll < 0.38f -> RoadHazardKind.LANDSLIDE
                    curTrack.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.32f -> RoadHazardKind.LANDSLIDE
                    roll < 0.52f -> RoadHazardKind.POTHOLE
                    canHaveCattle && !curTrack.isUrban && roll < 0.70f -> RoadHazardKind.CATTLE
                    roll < 0.84f -> RoadHazardKind.SPEED_BREAKER
                    else -> RoadHazardKind.ROADWORK_ZONE
                }
                curTrack.worldRegion == "OCEANIA" -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.STUNT_RAMP
                    curTrack.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.30f -> RoadHazardKind.POTHOLE
                    roll < 0.56f -> RoadHazardKind.LANDSLIDE
                    roll < 0.76f -> RoadHazardKind.ROADWORK_ZONE
                    roll < 0.90f -> RoadHazardKind.PEDESTRIAN
                    else -> RoadHazardKind.BARRICADE
                }
                curTrack.biome.weather == RashWeather.SNOW -> when {
                    // No cattle on snow/blizzard tracks anywhere — replaced with landslide/ice hazards
                    (hzId % 8 == 0) -> RoadHazardKind.STUNT_RAMP
                    roll < 0.32f -> RoadHazardKind.LANDSLIDE
                    roll < 0.56f -> RoadHazardKind.POTHOLE
                    roll < 0.74f -> RoadHazardKind.OIL_SLICK
                    roll < 0.88f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.WATER_PUDDLE
                }
                curTrack.biome.isNight -> when {
                    (hzId % 5 == 0) -> RoadHazardKind.TRAFFIC_SIGNAL
                    (hzId % 8 == 0) -> RoadHazardKind.BARRICADE
                    roll < 0.32f -> RoadHazardKind.OIL_SLICK
                    roll < 0.58f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.78f -> RoadHazardKind.ROADWORK_ZONE
                    else -> RoadHazardKind.STUNT_RAMP
                }
                curTrack.dirtAmount > 0.50f -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.STUNT_RAMP
                    roll < 0.32f -> RoadHazardKind.POTHOLE
                    roll < 0.56f -> RoadHazardKind.LANDSLIDE
                    canHaveCattle && roll < 0.72f -> RoadHazardKind.CATTLE
                    roll < 0.86f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.SPEED_BREAKER
                }
                curTrack.biome.wetAsphalt -> when {
                    (hzId % 6 == 0) -> RoadHazardKind.BARRICADE
                    roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.56f -> RoadHazardKind.OIL_SLICK
                    roll < 0.76f -> RoadHazardKind.POTHOLE
                    roll < 0.90f -> RoadHazardKind.ROADWORK_ZONE
                    else -> RoadHazardKind.PEDESTRIAN
                }
                else -> when {
                    (hzId % 6 == 0) -> RoadHazardKind.TRAFFIC_SIGNAL
                    (hzId % 9 == 0) -> RoadHazardKind.STUNT_RAMP
                    roll < 0.28f -> RoadHazardKind.ROADWORK_ZONE
                    roll < 0.52f -> RoadHazardKind.POTHOLE
                    roll < 0.70f -> RoadHazardKind.BARRICADE
                    roll < 0.85f -> RoadHazardKind.OIL_SLICK
                    else -> RoadHazardKind.PEDESTRIAN
                }
            })
            fun addBranchHazard(branch: RouteBranch, hKind: RoadHazardKind) {
                val hLaneX = when (hKind) {
                    RoadHazardKind.TRAFFIC_SIGNAL -> 0f
                    RoadHazardKind.SPEED_BREAKER -> 0f
                    RoadHazardKind.STUNT_RAMP -> if (Random.nextBoolean()) -0.35f else 0.35f
                    RoadHazardKind.BARRICADE -> if (Random.nextBoolean()) -0.45f else 0.45f
                    RoadHazardKind.ROADWORK_ZONE -> if (Random.nextBoolean()) -0.52f else 0.52f
                    RoadHazardKind.LANDSLIDE -> if (Random.nextBoolean()) -0.68f else 0.68f
                    RoadHazardKind.OIL_SLICK -> (Random.nextFloat() * 1.1f - 0.55f)
                    RoadHazardKind.WATER_PUDDLE -> (Random.nextFloat() * 1.2f - 0.6f)
                    RoadHazardKind.CATTLE -> (Random.nextFloat() * 1.4f - 0.7f)
                    RoadHazardKind.DOG_PACK -> if (Random.nextBoolean()) -0.78f else 0.78f
                    RoadHazardKind.PEDESTRIAN -> if (Random.nextBoolean()) -0.82f else 0.82f
                    RoadHazardKind.POTHOLE -> (Random.nextFloat() * 1.3f - 0.65f)
                }
                val hVx = when (hKind) {
                    RoadHazardKind.CATTLE -> (if (hLaneX < 0f) 0.14f else -0.14f)
                    RoadHazardKind.PEDESTRIAN -> (if (hLaneX < 0f) 0.28f else -0.28f)
                    RoadHazardKind.DOG_PACK -> (if (hLaneX < 0f) 0.55f else -0.55f)
                    else -> 0f
                }
                val candidate = RoadHazard(
                    id = hzId,
                    kind = hKind,
                    x = hLaneX,
                    z = hzZ,
                    vx = hVx,
                    signalPhase = if (hKind == RoadHazardKind.TRAFFIC_SIGNAL) 1.0f else Random.nextFloat() * 9.5f,
                    branch = branch
                )
                val obstacle = laneObstacleForHazard(candidate)
                if (obstacle == null || canAddLaneObstacle(obstacle)) {
                    simHazards.add(candidate)
                    hzId++
                }
            }

            fun archHazard(arch: BranchArchetype): RoadHazardKind = sanitizeHazard(when (arch) {
                BranchArchetype.DIRT_SHORTCUT -> when (hzId % 4) {
                    0 -> RoadHazardKind.STUNT_RAMP
                    1 -> RoadHazardKind.POTHOLE
                    2 -> if (canHaveCattle) RoadHazardKind.CATTLE else RoadHazardKind.LANDSLIDE
                    else -> RoadHazardKind.LANDSLIDE
                }
                BranchArchetype.EXPRESS_TUNNEL -> when (hzId % 3) {
                    0 -> RoadHazardKind.OIL_SLICK
                    1 -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.POTHOLE
                }
                BranchArchetype.COAST_CAUSEWAY -> when (hzId % 3) {
                    0 -> RoadHazardKind.WATER_PUDDLE
                    1 -> RoadHazardKind.OIL_SLICK
                    else -> RoadHazardKind.ROADWORK_ZONE
                }
                BranchArchetype.CANYON_GORGE -> when (hzId % 3) {
                    0 -> RoadHazardKind.LANDSLIDE
                    1 -> RoadHazardKind.STUNT_RAMP
                    else -> RoadHazardKind.POTHOLE
                }
                BranchArchetype.SKY_VIADUCT -> when (hzId % 3) {
                    0 -> RoadHazardKind.ROADWORK_ZONE
                    1 -> RoadHazardKind.OIL_SLICK
                    else -> RoadHazardKind.STUNT_RAMP
                }
                BranchArchetype.MAIN_ARTERY -> kind
            })

            val splitMouth = simForks.any { hzZ in (it.startZ - 20f)..(it.commitZ + 18f) }
            val insideFork = simForks.firstOrNull { hzZ in (it.commitZ + 18f)..(it.endZ - 32f) }
            if (insideFork != null) {
                addBranchHazard(RouteBranch.LEFT, archHazard(insideFork.left.archetype))
                addBranchHazard(RouteBranch.RIGHT, archHazard(insideFork.right.archetype))
            } else if (!splitMouth) {
                addBranchHazard(RouteBranch.MAIN, kind)
            }

            // Tighter hazard spacing on higher difficulty tiers while staying cleanly dodgeable
            val gap = (138f - tier * 6.5f + Random.nextFloat() * 74f).coerceAtLeast(94f)
            hzZ += gap
        }

        // Seed opening road nitro canisters so players immediately spot glowing pickups ahead!
        spawnNitroPickup(95f, diff)
        spawnNitroPickup(210f, diff)
        spawnNitroPickup(340f, diff)
        spawnNitroPickup(475f, diff)

        sfx.playCountdownBeep(isGo = false)
        _state.update {
            it.copy(
                screen = RashScreen.RACE,
                selectedTrackIndex = safeIdx,
                trackName = curTrack.name,
                trackLength = curTrack.lengthMeters,
                segments = simSegments,
                forks = simForks,
                activeBranch = RouteBranch.MAIN,
                activeForkIndex = -1,
                upcomingFork = null,
                aimedBranch = if (curTrack.isLeftHandTraffic) RouteBranch.LEFT else RouteBranch.RIGHT,
                shortcutsTaken = 0,
                playerX = if (curTrack.isLeftHandTraffic) -0.26f else 0.26f,
                playerZ = 0f,
                playerSpeed = 0f,
                playerLean = 0f,
                leanDeg = 0f,
                playerY = 0f,
                playerVy = 0f,
                pitch = 0f,
                gear = 1,
                rpm = 0.25f,
                shiftFlash = 0f,
                tireSlip = 0f,
                drafting = false,
                isScrapingRail = false,
                roadSlope = 0f,
                suspOffset = 0f,
                gripLoad = 0f,
                surfaceGrip = 1f,
                dragForceG = 0f,
                inTunnel = false,
                onBridge = false,
                wobbleAmp = 0f,
                playerHp = maxHp,
                playerMaxHp = maxHp,
                nitroFuel = 0.32f,
                driftCharge = 0f,
                isNitroActive = false,
                isBraking = false,
                offRoad = false,
                crashTimer = 0f,
                crashSpin = 0f,
                attackAnim = 0f,
                raceTimeSec = 0f,
                position = curTrack.rivalCount + 1,
                totalRacers = curTrack.rivalCount + 1,
                raceTakedowns = 0,
                raceNearMisses = 0,
                raceCashEarned = 0,
                cash = postEntryCash,
                isIllegalRace = illegal,
                entryFeePaid = entryFee,
                entryErrorMessage = null,
                copHeat = if (illegal) 0.24f else 0f,
                bustMeter = 0f,
                sirenActive = illegal,
                shakeAmp = 0f,
                flashAlpha = 0f,
                skyOffset = 0f,
                comboCount = 0,
                comboTimer = 0f,
                eventBanner = when {
                    illegal -> "ILLEGAL HEAT • -$${entryFee}"
                    isBossRace -> "BOSS DUEL"
                    else -> "GET READY"
                },
                eventBannerSub = when {
                    illegal -> "${curTrack.drivingSideInstruction} • +35% BLACK MARKET PAYOUT"
                    isBossRace && bossName != null -> "$bossName • ${curTrack.drivingSideInstruction}"
                    else -> "${curTrack.name} • ${curTrack.drivingSideInstruction}"
                },
                eventBannerColor = when {
                    illegal -> Color(0xFFFF4D6D)
                    isBossRace -> Color(0xFFFFD166)
                    else -> curTrack.accent
                },
                pbTimeSec = prevBestTime,
                pbDeltaSec = null,
                isBossRace = isBossRace,
                bossName = bossName,
                rivals = simRivals.toList(),
                traffic = simTraffic.toList(),
                hazards = simHazards.toList(),
                nitroPickups = simPickups.toList(),
                bulletTracers = emptyList(),
                sparks = emptyList(),
                popups = emptyList(),
                activeCoincidence = null,
                oddsMultiplier = 1.0f,
                gunfireAlertTimer = 0f,
                muzzleFlashAlpha = 0f,
                overlay = RashOverlay.None,
                countdownTimer = 1.8f,
                threatLeft = 0f,
                threatRight = 0f,
                upcomingHazardLabel = null,
                upcomingHazardDistM = 0,
                upcomingHazardColor = Color(0xFFFFB74D),
                lightningFlash = 0f,
                waterSplashTimer = 0f,
                heatStars = if (illegal) 1 else 0,
                speedTrapsHit = 0,
                slowMoTimer = 0f,
                invulnTimer = 0f,
                steerButtonDir = 0f,
                killFeed = emptyList(),
                nowPlayingTrack = trackMusic.title,
                nowPlayingGenre = trackMusic.genre.name.replace('_', ' ')
            )
        }
    }

    fun openTracks() {
        sfx.playDetentTick()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.TRACKS,
                overlay = RashOverlay.None,
                entryErrorMessage = null,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun openGarage() {
        sfx.playDetentTick()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.GARAGE,
                overlay = RashOverlay.None,
                entryErrorMessage = null,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun openProfile() {
        sfx.playDetentTick()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.PROFILE,
                overlay = RashOverlay.None,
                entryErrorMessage = null,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun openStudio3D() {
        sfx.playDetentTick()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.STUDIO_3D,
                overlay = RashOverlay.None,
                entryErrorMessage = null,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun clearEntryError() {
        _state.update { it.copy(entryErrorMessage = null) }
    }

    fun updateRiderName(rawName: String) {
        val clean = rawName.trim().uppercase().replace(Regex("[^A-Z0-9 \\-_]"), "").take(18)
        if (clean.isEmpty()) return
        sfx.playDetentTick()
        val updated = _state.value.riderProfile.copy(riderName = clean)
        persistRiderProfile(updated)
        _state.update { it.copy(riderProfile = updated) }
    }

    fun reinstateLicense() {
        val s = _state.value
        val prof = s.riderProfile
        val cost = RashStoryline.reinstateFeeCash(prof.licensePoints, prof.licenseStatus)
        if (cost <= 0 || s.cash < cost) {
            sfx.playErrorSoft()
            return
        }
        sfx.playUpgrade()
        val newCash = (s.cash - cost).coerceAtLeast(0)
        val entry = "LICENSE REINSTATED • -$${cost} CLERK FINE"
        val updatedProf = prof.copy(
            licensePoints = 0,
            licenseStatus = RashLicenseStatus.VALID,
            recentActivityLog = (listOf(entry) + prof.recentActivityLog).take(10)
        )
        persistRiderProfile(updatedProf)
        _state.update {
            it.copy(
                cash = newCash,
                riderProfile = updatedProf,
                entryErrorMessage = null
            )
        }
        persistEconomy()
    }

    fun goHome() {
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playDetentTick()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        nitroHeld = false
        brakeHeld = false
        draggingSteer = false
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        controlsReturnOverlay = RashOverlay.None
        settingsReturnOverlay = RashOverlay.None
        _state.update {
            it.copy(
                screen = RashScreen.HOME,
                overlay = RashOverlay.None,
                joystickDeflectionX = 0f,
                joystickDeflectionY = 0f,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun togglePause() {
        sfx.playDetentTick()
        nitroHeld = false
        brakeHeld = false
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        _state.update {
            when (it.overlay) {
                RashOverlay.None -> {
                    sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
                    music.setPaused(true)
                    it.copy(overlay = RashOverlay.Paused, joystickDeflectionX = 0f, joystickDeflectionY = 0f)
                }
                RashOverlay.Paused -> {
                    music.setPaused(false)
                    it.copy(overlay = RashOverlay.None)
                }
                else -> it
            }
        }
    }

    fun openSettings() {
        sfx.playDetentTick()
        val cur = _state.value.overlay
        if (cur == RashOverlay.Paused) {
            settingsReturnOverlay = RashOverlay.Paused
        } else if (cur != RashOverlay.Settings) {
            settingsReturnOverlay = RashOverlay.None
        }
        _state.update { it.copy(overlay = RashOverlay.Settings) }
    }

    fun openControls() {
        sfx.playDetentTick()
        val cur = _state.value.overlay
        controlsReturnOverlay = if (cur == RashOverlay.Paused || cur == RashOverlay.Settings) cur else RashOverlay.None
        _state.update { it.copy(overlay = RashOverlay.Controls) }
    }

    fun closeOverlay() {
        sfx.playDetentTick()
        val cur = _state.value.overlay
        val next = when (cur) {
            RashOverlay.Controls -> controlsReturnOverlay.also { controlsReturnOverlay = RashOverlay.None }
            RashOverlay.Settings -> settingsReturnOverlay.also { settingsReturnOverlay = RashOverlay.None }
            else -> {
                controlsReturnOverlay = RashOverlay.None
                settingsReturnOverlay = RashOverlay.None
                RashOverlay.None
            }
        }
        if (next == RashOverlay.None) {
            music.setPaused(false)
        }
        _state.update { it.copy(overlay = next) }
    }

    fun selectOrBuyBike(bikeId: Int) {
        val bike = RashCatalog.bikeByIdOrNull(bikeId) ?: return
        val s = _state.value
        if (bikeId in s.ownedBikeIds) {
            sfx.playDetentTick()
            cachedBike = bike
            _state.update { it.copy(playerBikeId = bikeId) }
            persistEconomy()
        } else if (s.cash >= bike.price) {
            sfx.playRashTakedown()
            cachedBike = bike
            _state.update {
                it.copy(
                    cash = it.cash - bike.price,
                    ownedBikeIds = it.ownedBikeIds + bikeId,
                    playerBikeId = bikeId
                )
            }
            persistEconomy()
        } else {
            sfx.playErrorSoft()
        }
    }

    fun selectOrBuyOperator(operatorId: Int) {
        val op = RashCatalog.operatorByIdOrNull(operatorId) ?: return
        val s = _state.value
        if (operatorId in s.ownedOperatorIds) {
            sfx.playDetentTick()
            cachedOp = op
            _state.update { it.copy(selectedOperatorId = operatorId) }
            persistEconomy()
        } else if (s.cash >= op.price) {
            sfx.playRashTakedown()
            cachedOp = op
            _state.update {
                it.copy(
                    cash = it.cash - op.price,
                    ownedOperatorIds = it.ownedOperatorIds + operatorId,
                    selectedOperatorId = operatorId
                )
            }
            persistEconomy()
        } else {
            sfx.playErrorSoft()
        }
    }

    fun selectOrBuyWeapon(weapon: RashWeapon) {
        val s = _state.value
        if (weapon in s.ownedWeapons) {
            sfx.playDetentTick()
            _state.update { it.copy(equippedWeapon = weapon) }
            persistEconomy()
        } else if (s.cash >= weapon.price) {
            sfx.playRashChainClang()
            _state.update {
                it.copy(
                    cash = it.cash - weapon.price,
                    ownedWeapons = it.ownedWeapons + weapon,
                    equippedWeapon = weapon
                )
            }
            persistEconomy()
        } else {
            sfx.playErrorSoft()
        }
    }

    fun upgradeStat(stat: String) {
        val s = _state.value
        val cur = when (stat) {
            "engine" -> s.engineLevel
            "armor" -> s.armorLevel
            "nitro" -> s.nitroLevel
            else -> return
        }
        val cost = RashCatalog.upgradeCost(cur)
        if (cost <= 0 || s.cash < cost) {
            sfx.playErrorSoft()
            return
        }
        sfx.playUpgrade()
        _state.update {
            when (stat) {
                "engine" -> it.copy(cash = it.cash - cost, engineLevel = cur + 1)
                "armor" -> it.copy(cash = it.cash - cost, armorLevel = cur + 1)
                else -> it.copy(cash = it.cash - cost, nitroLevel = cur + 1)
            }
        }
        persistEconomy()
    }

    fun toggleSound() {
        val next = !_state.value.soundEnabled
        sfx.soundEnabled = next
        prefs.edit().putBoolean("sound", next).apply()
        _state.update { it.copy(soundEnabled = next) }
        if (next) sfx.playSfxPreview()
    }

    fun toggleEngine() {
        val next = !_state.value.engineEnabled
        sfx.engineEnabled = next
        prefs.edit().putBoolean("engine_enabled", next).apply()
        _state.update { it.copy(engineEnabled = next) }
        if (next) sfx.playEnginePreview()
    }

    fun setEngineVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.engineVolume = clamped
        prefs.edit().putFloat("engine_volume", clamped).apply()
        _state.update { it.copy(engineVolume = clamped) }
        sfx.playEnginePreview()
    }

    fun toggleMusic() {
        val next = !_state.value.musicEnabled
        music.musicEnabled = next
        prefs.edit().putBoolean("music_enabled", next).apply()
        _state.update { it.copy(musicEnabled = next) }
    }

    fun setMusicVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        music.musicVolume = clamped
        prefs.edit().putFloat("music_volume", clamped).apply()
        _state.update { it.copy(musicVolume = clamped) }
    }

    fun onAudioBecomingNoisy() {
        music.onAudioBecomingNoisy()
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        _state.update { s ->
            if (s.screen == RashScreen.RACE && s.overlay == RashOverlay.None) {
                s.copy(overlay = RashOverlay.Paused, joystickDeflectionX = 0f, joystickDeflectionY = 0f)
            } else {
                s
            }
        }
    }

    fun setAppPaused(paused: Boolean) {
        if (paused) {
            appPausedFlow.value = true
            nitroHeld = false
            brakeHeld = false
            draggingSteer = false
            steerInput = 0f
            steerBtnInput = 0f
            joystickActive = false
            joystickInputX = 0f
            joystickInputY = 0f
            joystickBraking = false
            music.setPaused(true)
            sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
            _state.update { s ->
                if (s.screen == RashScreen.RACE && s.overlay == RashOverlay.None) {
                    s.copy(
                        overlay = RashOverlay.Paused,
                        steerButtonDir = 0f,
                        joystickDeflectionX = 0f,
                        joystickDeflectionY = 0f
                    )
                } else {
                    s
                }
            }
        } else {
            val st = _state.value
            val stayPaused = st.overlay == RashOverlay.Paused ||
                (st.overlay == RashOverlay.Settings && settingsReturnOverlay == RashOverlay.Paused) ||
                (st.overlay == RashOverlay.Controls && controlsReturnOverlay == RashOverlay.Paused)
            music.setPaused(stayPaused)
            appPausedFlow.value = false
        }
    }

    fun toggleHaptics() {
        val next = !_state.value.hapticsEnabled
        sfx.hapticsEnabled = next
        prefs.edit().putBoolean("haptics", next).apply()
        _state.update { it.copy(hapticsEnabled = next) }
        if (next) sfx.playHapticPreview()
    }

    fun toggleCalmMode() {
        val next = !_state.value.calmMode
        sfx.playDetentTick()
        prefs.edit().putBoolean("calm_mode", next).apply()
        _state.update { it.copy(calmMode = next) }
    }

    fun setGraphicsQuality(quality: RashGraphicsQuality) {
        sfx.playDetentTick()
        prefs.edit().putString("graphics_quality", quality.name).apply()
        _state.update { it.copy(graphicsQuality = quality) }
    }

    fun setDifficulty(difficulty: RashDifficulty) {
        sfx.playDetentTick()
        prefs.edit().putString("difficulty", difficulty.name).apply()
        _state.update { it.copy(difficulty = difficulty) }
    }

    fun setSfxVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.sfxVolume = clamped
        prefs.edit().putFloat("sfx_volume", clamped).apply()
        _state.update { it.copy(sfxVolume = clamped) }
        sfx.playSfxPreview()
    }

    fun setHapticIntensity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.hapticIntensity = clamped
        prefs.edit().putFloat("haptic_intensity", clamped).apply()
        _state.update { it.copy(hapticIntensity = clamped) }
        sfx.playHapticPreview()
    }

    fun cycleCameraView() {
        sfx.playDetentTick()
        _state.update { s ->
            val values = RashCameraView.entries
            val next = values[(values.indexOf(s.cameraView) + 1) % values.size]
            s.copy(cameraView = next)
        }
    }

    fun toggleMinimap() {
        sfx.playDetentTick()
        _state.update { it.copy(showMap = !it.showMap) }
    }

    private fun updateControlConfig(transform: (RashControlConfig) -> RashControlConfig) {
        val next = transform(_state.value.controlConfig)
        persistControlConfig(next)
        _state.update { it.copy(controlConfig = next) }
    }

    fun setSteerMode(mode: RashSteerMode) {
        sfx.playDetentTick()
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        steerBtnInput = 0f
        updateControlConfig { it.copy(steerMode = mode) }
    }

    fun setJoystickStyle(style: RashJoystickStyle) {
        sfx.playDetentTick()
        updateControlConfig { it.copy(joystickStyle = style) }
    }

    fun setHandedness(handedness: RashHandedness) {
        sfx.playDetentTick()
        updateControlConfig { it.copy(handedness = handedness) }
    }

    fun setSteerSensitivity(value: Float) {
        updateControlConfig { it.copy(steerSensitivity = value.coerceIn(0.60f, 1.65f)) }
    }

    fun setSteerDeadzone(value: Float) {
        updateControlConfig { it.copy(steerDeadzone = value.coerceIn(0f, 0.22f)) }
    }

    fun setControlScale(value: Float) {
        updateControlConfig { it.copy(controlScale = value.coerceIn(0.80f, 1.25f)) }
    }

    fun setHudOpacity(value: Float) {
        updateControlConfig { it.copy(hudOpacity = value.coerceIn(0.45f, 1.0f)) }
    }

    fun toggleRoadDrag() {
        sfx.playDetentTick()
        updateControlConfig { it.copy(roadDragEnabled = !it.roadDragEnabled) }
    }

    fun toggleJoystickBrakePull() {
        sfx.playDetentTick()
        joystickBraking = false
        updateControlConfig { it.copy(joystickBrakePull = !it.joystickBrakePull) }
    }

    fun toggleInvertTilt() {
        sfx.playDetentTick()
        updateControlConfig { it.copy(invertTilt = !it.invertTilt) }
    }

    fun adjustSteerYOffset(deltaDp: Float) {
        sfx.playDetentTick()
        updateControlConfig { it.copy(steerYOffsetDp = (it.steerYOffsetDp + deltaDp).coerceIn(-24f, 20f)) }
    }

    fun adjustActionYOffset(deltaDp: Float) {
        sfx.playDetentTick()
        updateControlConfig { it.copy(actionYOffsetDp = (it.actionYOffsetDp + deltaDp).coerceIn(-24f, 20f)) }
    }

    fun applyControlPreset(preset: RashControlPreset) {
        sfx.playHoldSwap()
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        steerBtnInput = 0f
        updateControlConfig { cur ->
            when (preset) {
                RashControlPreset.PRO_STICK -> RashControlConfig(
                    steerMode = RashSteerMode.JOYSTICK,
                    joystickStyle = RashJoystickStyle.FLOATING,
                    handedness = RashHandedness.STANDARD,
                    steerSensitivity = 1.08f,
                    steerDeadzone = 0.06f,
                    controlScale = 1.0f,
                    hudOpacity = 0.88f,
                    roadDragEnabled = true,
                    joystickBrakePull = true,
                    tiltZeroOffsetDeg = cur.tiltZeroOffsetDeg
                )
                RashControlPreset.ARCADE_PADS -> RashControlConfig(
                    steerMode = RashSteerMode.BUTTONS,
                    handedness = RashHandedness.STANDARD,
                    steerSensitivity = 1.0f,
                    steerDeadzone = 0.05f,
                    controlScale = 1.05f,
                    hudOpacity = 0.92f,
                    roadDragEnabled = true,
                    tiltZeroOffsetDeg = cur.tiltZeroOffsetDeg
                )
                RashControlPreset.GYRO_TILT -> RashControlConfig(
                    steerMode = RashSteerMode.TILT,
                    handedness = RashHandedness.STANDARD,
                    steerSensitivity = 1.15f,
                    steerDeadzone = 0.09f,
                    controlScale = 1.0f,
                    hudOpacity = 0.85f,
                    roadDragEnabled = true,
                    tiltZeroOffsetDeg = tiltRawDeg.coerceIn(-35f, 35f)
                )
                RashControlPreset.LEFTY_PRO -> RashControlConfig(
                    steerMode = RashSteerMode.JOYSTICK,
                    joystickStyle = RashJoystickStyle.FLOATING,
                    handedness = RashHandedness.LEFT_HANDED,
                    steerSensitivity = 1.08f,
                    steerDeadzone = 0.06f,
                    controlScale = 1.0f,
                    hudOpacity = 0.88f,
                    roadDragEnabled = true,
                    joystickBrakePull = true,
                    tiltZeroOffsetDeg = cur.tiltZeroOffsetDeg
                )
            }
        }
    }

    fun resetControlDefaults() {
        sfx.playDetentTick()
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        steerBtnInput = 0f
        updateControlConfig { RashControlConfig() }
    }

    internal fun pauseLoopForTest() {
        loopJob?.cancel()
        loopJob = null
    }

    internal fun stepSimulationForTest(dt: Float) {
        stepFrame(dt.coerceIn(0.006f, 0.032f))
    }

    internal fun disableRaceActorsForTest() = synchronized(simulationLock) {
        raceActorsDisabledForTest = true
        simRivals.clear()
        simTraffic.clear()
        simHazards.clear()
        _state.update { it.copy(rivals = emptyList(), traffic = emptyList(), hazards = emptyList()) }
    }

    internal fun equipForTest(
        bikeId: Int,
        weapon: RashWeapon,
        engineLvl: Int = 0,
        armorLvl: Int = 0,
        nitroLvl: Int = 0
    ) {
        _state.update {
            it.copy(
                cash = max(it.cash, 600),
                playerBikeId = bikeId,
                ownedBikeIds = it.ownedBikeIds + bikeId,
                equippedWeapon = weapon,
                ownedWeapons = it.ownedWeapons + weapon,
                engineLevel = engineLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                armorLevel = armorLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                nitroLevel = nitroLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)
            )
        }
    }

    internal fun triggerBustForTest() {
        finishFail("BUSTED", _state.value.raceCashEarned)
    }

    internal fun triggerFinishForTest(place: Int = 1) {
        val s = _state.value
        for (i in simRivals.indices) {
            val r = simRivals[i]
            if (!r.isCop) {
                simRivals[i] = r.copy(z = if (i < place - 1) curTrack.lengthMeters + 50f else curTrack.lengthMeters - 40f)
            }
        }
        completeRace(
            raceTime = max(18.5f, s.raceTimeSec),
            takedowns = s.raceTakedowns,
            nearMisses = s.raceNearMisses,
            combatCash = s.raceCashEarned,
            totalTakedowns = s.totalTakedowns,
            topSpeedEver = s.topSpeedEver
        )
    }

    internal fun setCashForTest(amount: Int) {
        val clamped = amount.coerceAtLeast(0)
        prefs.edit().putInt("cash", clamped).apply()
        _state.update { it.copy(cash = clamped) }
    }

    override fun onCleared() {
        super.onCleared()
        loopJob?.cancel()
        music.onAudioFocusStateChanged = null
        music.release()
        sfx.release()
    }
}
