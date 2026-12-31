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

class RashViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = RashPrefsRepository(
        application.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
    )
    private val sfx = SoundEffects(application.applicationContext)
    private val music = RashMusicEngine(application.applicationContext)

    internal var billingPort: BillingPort = LocalStorefrontBillingPort
    internal var rewardedOfferPort: RewardedOfferPort = LocalRewardedOfferPort

    private fun todayEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    private val _state = MutableStateFlow(RashUiState())
    val state: StateFlow<RashUiState> = _state.asStateFlow()

    @Volatile
    var liveRenderState: RashUiState = _state.value
        private set

    private val appPausedFlow = MutableStateFlow(false)

    private var loopJob: Job? = null
    private var nextFxId = 1L
    private var nextTrafficId = 1
    private var raceCrashesCount = 0
    private var raceEvadedCops = 0
    private var hitStopTimer = 0f
    private var bannerTimer = 0f
    private var steerInput = 0f          // -1..1 from drag
    private var draggingSteer = false
    private var nitroHeld = false
    private var gasHeld = false
    private var brakeHeld = false
    private var sirenChirpTimer = 0f
    private var trafficSpawnAccum = 0f
    private var trafficOncomingStreak = 0
    private var trafficSameWayStreak = 0
    private var finishFlag = false

    private var simRivals = mutableListOf<RivalRider>()
    private var simTraffic = mutableListOf<TrafficCar>()
    private var simHazards = mutableListOf<RoadHazard>()
    private var simPickups = mutableListOf<NitroPickup>()
    private var cachedPickupsSnap: List<NitroPickup> = emptyList()
    private var pickupsDirty = false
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
    private var playerYawRad = 0f
    private var playerYawRate = 0f
    private var driftSlipRad = 0f
    private var isDriftingNow = false
    private var prevRoadSlope = 0f
    private var suspOffset = 0f
    private var suspVel = 0f
    private var wobbleAmp = 0f
    private var hitSideFlash = 0
    private var impactFlashAlpha = 0f
    private var impactFlashColor = Color(0xFFFF8826)
    private var impactRollOffset = 0f
    private var impactRollVel = 0f
    private var impactBlurAmt = 0f
    private var healFlashAlpha = 0f
    private var healthPickupAccum = 0f
    private var prevDrafting = false
    private var prevDraftingHeavyTruck = false
    private var draftCharge = 0f
    private var hornCooldown = 0f
    private var lastCountdownSec = -1
    private var countdownTimer = 0f
    private var waterSplashTimer = 0f
    private var oilSlipTimer = 0f
    private var shiftCutTimer = 0f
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
    private var announcedFinalStretch: Boolean = false

    // --- Signal Trap Engine (EventBus + Petty AI + Pool + Exit Manager) ---
    private val signalTrapConfig = SignalTrapConfig()
    private val signalTrapBus = SignalTrapEventBus()
    private val trafficPool = TrafficAI.TrafficCarPool(GameConstants.TRAFFIC_POOL_CAPACITY)
    private var activeSignal: SignalDirection = SignalDirection.NONE
    private var signalJustCancelled: Boolean = false
    private var signalBlinkTimer: Float = 0f
    private var signalBlinkOn: Boolean = false
    private var exitObjective: ExitObjective? = null
    private var exitSequenceIdx: Int = 0
    private var postExitMergeTimer: Float = 0f
    private var postExitMergeSide: Int = 1
    private var reactionPip: PettyReactionPip? = null
    private var exitStamp: ExitResultStamp? = null
    private var baitedCount: Int = 0
    private var exitsCleared: Int = 0
    private var exitsMissed: Int = 0
    private var lastBaitTimeSec: Float = -10f
    private var lastCrashTimeSec: Float = -10f
    private var lastSignalSideCue: String? = null
    private var tireScreechCooldown: Float = 0f
    private var lastHudEmitNs: Long = 0L
    private var prevHudSignal: SignalDirection = SignalDirection.NONE
    private var prevHudBlockers: Int = 0
    private var prevHudExitsCount: Int = 0

    // Pass A & B: Closed Loop, Pro Car-Nav, Nitro Pool, Progressive Damage & Police Interceptors
    private val policePool = PoliceAI.PoliceInterceptorPool(GameConstants.POLICE_POOL_CAPACITY)
    private var currentLap: Int = 1
    private var totalLaps: Int = GameConstants.DEFAULT_TOTAL_LAPS
    private var endlessMode: Boolean = false
    private var lapStartTimeSec: Float = 0f
    private var bestLapSec: Float = 0f
    private var lapTimeCreditSec: Float = 0f
    private var bypassSurgeTimer: Float = 0f
    private var rerouteTimer: Float = 0f
    private var damageFlashAlpha: Float = 0f
    private var wreckSlowMo: Boolean = false
    private var wreckSlowMoTimer: Float = 0f
    private var bustedSlowMo: Boolean = false
    private var bustedSlowMoTimer: Float = 0f
    private var heatScore: Float = 0f
    private var heatLevel: Int = 0
    private var maxHeatReached: Int = 0
    private var prevHeatLevel: Int = 0
    private var bustBeepTimer: Float = 0f
    private var scrapeDmgAccum: Float = 0f
    private var lastNavSegIdx: Int = -1
    private var cachedNavCurvePreview: List<Float> = emptyList()
    private var stealthGraceTimer: Float = 0f

    companion object {
        private val GEAR_TOP_FRAC = floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f, 0.86f, 1.04f)
    }

    init {
        loadPersistentData()
        startLoop()
    }

    private fun loadPersistentData() {
        val cfg = prefsRepo.loadSettings()
        sfx.soundEnabled = cfg.soundEnabled
        sfx.engineEnabled = cfg.engineEnabled
        sfx.hapticsEnabled = cfg.hapticsEnabled
        sfx.sfxVolume = cfg.sfxVolume
        sfx.engineVolume = cfg.engineVolume
        sfx.hapticIntensity = cfg.hapticIntensity
        // Single AudioFocus owner coordinates Music and SFX/Engine
        music.onAudioFocusStateChanged = { pausedByFocus, duck ->
            sfx.audioFocusPaused = pausedByFocus
            sfx.audioFocusDuckFactor = duck
        }
        sfx.onImpactDuck = { d -> music.impactDuck = d }
        val gp = garageProfile
        music.musicEnabled = cfg.musicEnabled
        music.musicVolume = cfg.musicVolume
        music.setTrack(gp)
        music.intensity = MusicIntensity.MENU
        music.start()

        val econ = prefsRepo.loadEconomy()
        val records = prefsRepo.loadTrackRecords()
        curTrack = RashCatalog.tracks[0]
        simSegments = RashCatalog.buildSegments(curTrack)
        simForks = RashCatalog.buildForks(curTrack)
        val controlConfig = prefsRepo.loadControlConfig()
        val riderProfile = prefsRepo.loadRiderProfile()
        val today = todayEpochDay()
        val liveOps = prefsRepo.loadLiveOps(today)
        val totalStars = records.values.sumOf { it.stars }

        _state.update {
            it.copy(
                soundEnabled = cfg.soundEnabled,
                engineEnabled = cfg.engineEnabled,
                musicEnabled = cfg.musicEnabled,
                hapticsEnabled = cfg.hapticsEnabled,
                sfxVolume = cfg.sfxVolume,
                engineVolume = cfg.engineVolume,
                musicVolume = cfg.musicVolume,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' '),
                hapticIntensity = cfg.hapticIntensity,
                calmMode = cfg.calmMode,
                graphicsQuality = cfg.graphicsQuality,
                difficulty = cfg.difficulty,
                winStreak = econ.winStreak,
                cash = econ.cash,
                totalTakedowns = econ.totalTakedowns,
                topSpeedEver = econ.topSpeedEver,
                playerBikeId = econ.bikeId,
                ownedBikeIds = econ.ownedBikeIds,
                selectedOperatorId = econ.operatorId,
                ownedOperatorIds = econ.ownedOperatorIds,
                equippedWeapon = econ.weapon,
                ownedWeapons = econ.ownedWeapons,
                engineLevel = econ.engineLevel,
                tiresLevel = econ.tiresLevel,
                handlingLevel = econ.handlingLevel,
                brakesLevel = econ.brakesLevel,
                armorLevel = econ.armorLevel,
                nitroLevel = econ.nitroLevel,
                trackRecords = records,
                segments = simSegments,
                forks = simForks,
                trackName = curTrack.name,
                trackLength = curTrack.lengthMeters,
                controlConfig = controlConfig,
                riderProfile = riderProfile,
                tokens = liveOps.tokens,
                roadPassXp = liveOps.roadPassXp,
                roadPassVipUnlocked = liveOps.roadPassVipUnlocked,
                claimedFreePassTiers = liveOps.claimedFreePassTiers,
                claimedVipPassTiers = liveOps.claimedVipPassTiers,
                vipActive = liveOps.vipActive,
                starterPackPurchased = liveOps.starterPackPurchased,
                rankedRating = liveOps.rankedRating,
                totalTrackStars = totalStars,
                selectedPaintId = liveOps.selectedPaintId,
                ownedPaintIds = liveOps.ownedPaintIds,
                selectedUnderglowId = liveOps.selectedUnderglowId,
                ownedUnderglowIds = liveOps.ownedUnderglowIds,
                selectedNitroFlameId = liveOps.selectedNitroFlameId,
                ownedNitroFlameIds = liveOps.ownedNitroFlameIds,
                vanityPlateText = liveOps.vanityPlateText,
                loginStreakDay = liveOps.loginStreakDay,
                lastLoginClaimEpochDay = liveOps.lastLoginClaimEpochDay,
                dailySupplySpinDay = liveOps.dailySupplySpinDay,
                activeContracts = liveOps.activeContracts,
                contractEpochDay = liveOps.contractEpochDay,
                dailyFeaturedCompletedDay = liveOps.dailyFeaturedCompletedDay,
                vipDailyReviveDay = liveOps.vipDailyReviveDay,
                tutorialCompleted = liveOps.tutorialCompleted,
                ftueStep = if (liveOps.tutorialCompleted) 3 else 0
            )
        }
        sfx.setEngineSpec(RashCatalog.bikeById(econ.bikeId).engine)
        viewModelScope.launch {
            delay(220L)
            sfx.playAppBoot()
        }
    }

    private fun persistRiderProfile(p: RashRiderProfile) = prefsRepo.saveRiderProfile(p)

    private fun persistControlConfig(cfg: RashControlConfig) = prefsRepo.saveControlConfig(cfg)

    private fun loadTrackRecords(): Map<Int, TrackRecord> = prefsRepo.loadTrackRecords()

    private fun persistEconomy() = prefsRepo.saveEconomy(_state.value)

    private fun persistLiveOps() = prefsRepo.saveLiveOps(_state.value)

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
                    val rawDt = ((frameStartNs - lastNs) / 1_000_000_000f).coerceIn(0.004f, GameConstants.MAX_CLAMP_DT)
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
        val hud = _state.value
        if (hud.screen != RashScreen.RACE || hud.overlay != RashOverlay.None) {
            sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
            return
        }
        val s = liveRenderState

        // Hit-stop punch for heavy melee crits and takedowns
        if (hitStopTimer > 0f) {
            hitStopTimer -= realDt
            updateFx(realDt * 0.35f)
            val sparksSnap = snapshotSparksIfDirty()
            val popupsSnap = snapshotPopupsIfDirty()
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

        val inSlowMo = slowMoTimer > 0f || wreckSlowMo || bustedSlowMo
        if (slowMoTimer > 0f) {
            slowMoTimer = (slowMoTimer - realDt).coerceAtLeast(0f)
        }
        val rawDt = min(
            GameConstants.MAX_CLAMP_DT,
            when {
                wreckSlowMo || bustedSlowMo -> realDt * 0.35f
                inSlowMo && !s.calmMode -> realDt * 0.30f
                else -> realDt
            }
        )

        if (cachedBike.id != s.playerBikeId) cachedBike = RashCatalog.bikeById(s.playerBikeId)
        if (cachedOp.id != s.selectedOperatorId) cachedOp = RashCatalog.operatorById(s.selectedOperatorId)
        val bike = cachedBike
        val op = cachedOp
        val diff = s.difficulty
        val topSpeed = bike.baseTopSpeed + s.engineLevel * 8.5f + op.speedBonusMph
        val accelRate = bike.baseAccel + s.engineLevel * 6.5f
        val handling = bike.baseHandling + s.handlingLevel * 0.09f + s.engineLevel * 0.01f
        val tireGripMult = bike.baseGrip + s.tiresLevel * 0.085f
        val brakeDecel = 175f * (bike.brakeMult + s.brakesLevel * 0.14f)
        val nitroDurFactor = bike.baseNitro + s.nitroLevel * 0.14f
        var driftCharge = s.driftCharge

        var playerX = s.playerX
        var playerZ = s.playerZ
        var speed = s.playerSpeed
        var lean = s.playerLean
        var hp = s.playerHp
        var nitroFuel = s.nitroFuel
        var crashTimer = s.crashTimer
        var crashSpin = s.crashSpin
        var attackAnim = (s.attackAnim - realDt * (if (inSlowMo) 1.15f else 2.25f)).coerceAtLeast(0f)
        var bustMeter = s.bustMeter
        var shakeAmp = (s.shakeAmp - rawDt * (if (crashTimer > 0f || wreckSlowMo) 1.35f else 2.4f)).coerceAtLeast(0f)
        impactFlashAlpha = (impactFlashAlpha - rawDt * 2.6f).coerceAtLeast(0f)
        damageFlashAlpha = (damageFlashAlpha - realDt * 2.4f).coerceAtLeast(0f)
        if (impactFlashAlpha <= 0.02f && damageFlashAlpha <= 0.02f) hitSideFlash = 0
        impactBlurAmt = (impactBlurAmt - rawDt * 1.85f).coerceAtLeast(0f)
        healFlashAlpha = (healFlashAlpha - rawDt * 1.75f).coerceAtLeast(0f)
        // Damped spring recovery for camera roll jolt from impacts
        impactRollVel += (-impactRollOffset * 48f - impactRollVel * 11.5f) * rawDt
        impactRollOffset = (impactRollOffset + impactRollVel * rawDt).coerceIn(-6.5f, 6.5f)
        if (abs(impactRollOffset) < 0.03f && abs(impactRollVel) < 0.08f) {
            impactRollOffset = 0f
            impactRollVel = 0f
        }
        val flashAlpha = max(impactFlashAlpha, damageFlashAlpha * 0.45f)
        val flashColor = impactFlashColor
        var raceTakedowns = s.raceTakedowns
        var raceNearMisses = s.raceNearMisses
        var raceCash = s.raceCashEarned
        var totalTakedowns = s.totalTakedowns
        var topSpeedEver = s.topSpeedEver
        var raceTime = s.raceTimeSec + rawDt
        if (bypassSurgeTimer > 0f) bypassSurgeTimer = (bypassSurgeTimer - rawDt).coerceAtLeast(0f)
        if (rerouteTimer > 0f) rerouteTimer = (rerouteTimer - realDt).coerceAtLeast(0f)
        if (stealthGraceTimer > 0f) stealthGraceTimer = (stealthGraceTimer - rawDt).coerceAtLeast(0f)

        if (hornCooldown > 0f) hornCooldown -= rawDt
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - rawDt).coerceAtLeast(0f)
        waterSplashTimer = (waterSplashTimer - rawDt * 1.4f).coerceAtLeast(0f)
        oilSlipTimer = (oilSlipTimer - rawDt).coerceAtLeast(0f)
        shiftCutTimer = (shiftCutTimer - rawDt).coerceAtLeast(0f)
        lightningFlash = 0f
        if ((curTrack.biome.weather == RashWeather.RAIN || curTrack.index == 3) && !s.calmMode) {
            lightningCooldown -= rawDt
            if (lightningCooldown <= 0f) {
                lightningCooldown = 16f + Random.nextFloat() * 12f
                sfx.playThunderRumble()
            }
        }

        // Event banner timeout
        if (bannerTimer > 0f) {
            bannerTimer -= rawDt
        }
        val activeBanner = if (bannerTimer > 0f) s.eventBanner else null
        val activeBannerSub = if (bannerTimer > 0f) s.eventBannerSub else null

        val segCount = simSegments.size.coerceAtLeast(1)
        val rawSegIdx = (playerZ / RashCatalog.segmentLengthMeters).toInt()
        val segIdx = ((rawSegIdx % segCount) + segCount) % segCount
        val segFrac = ((playerZ / RashCatalog.segmentLengthMeters) - rawSegIdx).coerceIn(0f, 1f)
        val prevSegIdx = (segIdx - 1 + segCount) % segCount
        val nextSegIdx = (segIdx + 1) % segCount
        val next2SegIdx = (segIdx + 2) % segCount
        val seg = simSegments[segIdx]
        val nextSeg = simSegments[nextSegIdx]
        val next2Seg = simSegments[next2SegIdx]
        val prevSeg = simSegments[prevSegIdx]
        // Smooth interpolated road slope (dy/dz) and vertical crest curvature across seamless closed loop
        val slopeHere = (nextSeg.elevation - prevSeg.elevation) / (2f * RashCatalog.segmentLengthMeters)
        val slopeAhead = (next2Seg.elevation - seg.elevation) / (2f * RashCatalog.segmentLengthMeters)
        val roadSlope = (slopeHere + (slopeAhead - slopeHere) * segFrac).coerceIn(-0.45f, 0.45f)
        val crestRate = (slopeAhead - slopeHere) / RashCatalog.segmentLengthMeters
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

        val controlLocked = wreckSlowMo || bustedSlowMo || crashTimer > 0f
        val effectiveBrake = !controlLocked && (brakeHeld || joystickBraking)
        val isNitro = !controlLocked && nitroHeld && nitroFuel > 0.01f && !effectiveBrake && countdownTimer <= 0f
        val effectiveGas = !controlLocked && (gasHeld || isNitro) && !effectiveBrake
        val (baseMinBoundX, baseMaxBoundX) = GameConstants.computePlayerLateralBounds(exitObjective, playerZ)
        if (postExitMergeTimer > 0f) {
            postExitMergeTimer = (postExitMergeTimer - rawDt).coerceAtLeast(0f)
            if (postExitMergeSide > 0 && playerX > baseMaxBoundX) {
                playerX = (playerX - rawDt * 0.65f).coerceAtLeast(baseMaxBoundX)
            } else if (postExitMergeSide < 0 && playerX < baseMinBoundX) {
                playerX = (playerX + rawDt * 0.65f).coerceAtMost(baseMinBoundX)
            }
        }
        val minLaneBoundX = if (postExitMergeTimer > 0f && postExitMergeSide < 0) {
            min(baseMinBoundX, playerX)
        } else baseMinBoundX
        val maxLaneBoundX = if (postExitMergeTimer > 0f && postExitMergeSide > 0) {
            max(baseMaxBoundX, playerX)
        } else baseMaxBoundX
        val offRoad = playerX < minLaneBoundX - 0.01f || playerX > maxLaneBoundX + 0.01f

        var playerY = s.playerY
        var playerVy = s.playerVy
        var pitch = s.pitch
        var gear = s.gear
        var rpm = s.rpm
        var shiftFlash = (s.shiftFlash - rawDt * 4.5f).coerceAtLeast(0f)
        var tireSlip = s.tireSlip
        var isScrapingRail = false
        var drafting = false
        var draftingHeavyTruck = false
        var gripLoad = 0f
        var dragForceG = 0f
        val dirtBonus = if (effDirtAmount > 0.30f) 1f + (bike.offRoadMult - 1f) * effDirtAmount else 1f
        val hydroplanePenalty = if (curTrack.biome.wetAsphalt && !effInTunnel && speed > 135f) {
            ((((speed - 135f) / 145f).coerceIn(0f, 1f)) * 0.09f / tireGripMult.coerceAtLeast(0.8f))
        } else 0f
        val baseSurfaceGrip = when {
            offRoad -> (0.52f * bike.offRoadMult * effTrackGrip * tireGripMult).coerceIn(0.42f, 1.32f)
            curTrack.biome.wetAsphalt && !effInTunnel -> ((0.88f - hydroplanePenalty) * effTrackGrip * dirtBonus * tireGripMult).coerceIn(0.60f, 1.32f)
            effOnBridge -> (0.90f * effTrackGrip * tireGripMult).coerceAtLeast(0.70f)
            else -> (effTrackGrip * dirtBonus * tireGripMult).coerceIn(0.70f, 1.38f)
        }
        val surfaceGrip = if (oilSlipTimer > 0f && !offRoad) (baseSurfaceGrip * 0.48f).coerceAtLeast(0.36f) else baseSurfaceGrip

        // Live aerodynamic slipstream wake detection (reuses previous frame's immutable traffic snapshot)
        if (crashTimer <= 0f && !wreckSlowMo && !bustedSlowMo && speed > 58f && playerY < 0.25f) {
            val liveTraffic = s.traffic
            for (ti in liveTraffic.indices) {
                val t = liveTraffic[ti]
                if (t.oncoming || t.aiState == PettyAiState.WRECKED) continue
                val dz = t.z - playerZ
                val dx = abs(t.x - playerX)
                if (t.kind == TrafficKind.HEAVY_TRUCK && dz in 6.5f..40f && dx < 0.34f) {
                    drafting = true
                    draftingHeavyTruck = true
                    break
                } else if (dz in 6.0f..28f && dx < 0.25f) {
                    drafting = true
                }
            }
        }
        if (drafting) {
            val chargeRate = if (draftingHeavyTruck) 0.78f else 0.55f
            val nitroTrickle = if (draftingHeavyTruck) 0.09f else 0.045f
            draftCharge = (draftCharge + rawDt * chargeRate).coerceAtMost(1f)
            nitroFuel = (nitroFuel + rawDt * nitroTrickle).coerceIn(0f, 1f)
        } else {
            draftCharge = (draftCharge - rawDt * 1.4f).coerceAtLeast(0f)
        }

        if (wreckSlowMo) {
            wreckSlowMoTimer -= realDt
            crashSpin += 340f * realDt
            speed = (speed - 52f * realDt).coerceAtLeast(0f)
            lateralVel *= 0.88f
            lean *= 0.86f
            leanVel = 0f
            pitch *= 0.88f
            tireSlip = 0.82f
            shakeAmp = max(shakeAmp, 0.18f)
            if (Random.nextFloat() < 0.45f) {
                emitSparks(0.5f + (Random.nextFloat() - 0.5f) * 0.16f, 0.74f, 3, Color(0xFFFF8826))
            }
            if (wreckSlowMoTimer <= 0f) {
                finishFail("WRECKED", raceCash)
                return
            }
        } else if (bustedSlowMo) {
            bustedSlowMoTimer -= realDt
            speed = (speed - 78f * realDt).coerceAtLeast(0f)
            lateralVel *= 0.82f
            lean *= 0.84f
            leanVel = 0f
            pitch *= 0.85f
            tireSlip = 0.28f
            if (bustedSlowMoTimer <= 0f) {
                finishFail("BUSTED", raceCash)
                return
            }
        } else if (crashTimer > 0f) {
            crashTimer -= rawDt
            crashSpin += rawDt * 4.5f
            if (crashTimer > 0.36f) {
                speed = (speed - 115f * rawDt).coerceAtLeast(14f)
            } else {
                speed = (speed + 38f * rawDt).coerceAtMost(36f)
            }
            playerX = (playerX * (1f - rawDt * 2.2f)).coerceIn(-1.12f, 1.12f)
            if (playerY > 0f) {
                playerY = (playerY - rawDt * 5.2f).coerceAtLeast(0f)
                playerVy = 0f
            }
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
                suspVel = -0.85f
                if (hp <= 0) {
                    wreckSlowMo = true
                    wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
                    sfx.playWreckedClosure()
                    return
                }
            }
        } else {
            // 1. Smooth automatic transmission readout scaled to equipped car's true top speed
            val maxPossibleMph = topSpeed + GameConstants.NITRO_TOP_SPEED_BONUS_MPH
            val gearMaxMph = maxPossibleMph * GEAR_TOP_FRAC[(gear - 1).coerceIn(0, 5)]
            val prevGearMin = if (gear <= 1) 0f else maxPossibleMph * GEAR_TOP_FRAC[gear - 2] * 0.78f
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
                        if (rpm in 0.72f..0.91f) {
                            speed = 36f
                            pushBanner("PERFECT LAUNCH!", "+36 MPH BOOST", Color(0xFF00F5D4), 1.6f)
                            sfx.playRashNitro()
                            shiftFlash = 0.9f
                        } else if (rpm > 0.93f) {
                            speed = 9f
                            tireSlip = 0.88f
                            pushBanner("WHEELSPIN!", "TRACTION LOST", Color(0xFFFF5252), 1.2f)
                        } else {
                            pushBanner("GO! GO! GO!", "${curTrack.name} • ${curTrack.drivingSideInstruction}", curTrack.accent, 1.3f)
                        }
                    }
                }
                if (effectiveGas || isNitro) {
                    rpm = (rpm + rawDt * 1.6f).coerceAtMost(0.98f)
                } else {
                    rpm = (rpm - rawDt * 1.4f).coerceAtLeast(0.22f)
                }
            } else {
                rpm = ((speed - prevGearMin) / (gearMaxMph - prevGearMin).coerceAtLeast(18f)).coerceIn(0.18f, 0.96f)
                if (rpm >= 0.92f && gear < 6 && !effectiveBrake) {
                    gear++
                    shiftFlash = 0.72f
                    shiftCutTimer = 0.068f
                    sfx.playUpshiftPop(cachedBike.engine)
                } else if (rpm < 0.28f && gear > 1) {
                    gear--
                }
            }

            // 2. Per-car Torque Curve, Quadratic Aero Drag, Slipstream Drag Reduction & Slope Gravity
            val prevSpeed = speed
            val cruiseSpeedMph = 50f
            val baseMaxSpeed = topSpeed
            val bypassBonus = if (bypassSurgeTimer > 0f) 20f else 0f
            val maxSedanSpeed = baseMaxSpeed + (if (isNitro) GameConstants.NITRO_TOP_SPEED_BONUS_MPH else 0f) + bypassBonus
            val minBrakeSpeed = 12f
            val speedRatio = (speed / maxSedanSpeed.coerceAtLeast(60f)).coerceIn(0f, 1.3f)
            val aeroDragMult = if (draftingHeavyTruck) 0.50f else if (drafting) 0.66f else 1.0f
            val aeroDragMphS = speedRatio * speedRatio * 24f * aeroDragMult
            val slopeGravityMphS = (-roadSlope * 42f).coerceIn(-16f, 18f)
            val gearTorqueMult = when (gear) {
                1 -> 1.24f
                2 -> 1.16f
                3 -> 1.08f
                4 -> 1.02f
                5 -> 0.97f
                else -> 0.93f
            }
            val shiftTorqueCut = if (shiftCutTimer > 0f && !isNitro) 0.42f else 1.0f
            val rpmBand = (0.86f + 0.30f * kotlin.math.sin((rpm.coerceIn(0.18f, 0.98f) - 0.14f) * Math.PI.toFloat())).coerceIn(0.84f, 1.18f)
            dragForceG = (aeroDragMphS / 32f).coerceIn(0f, 0.72f)

            if (isNitro) {
                nitroFuel = (nitroFuel - rawDt * (0.28f / nitroDurFactor.coerceAtLeast(0.8f))).coerceAtLeast(0f)
                val nitroThrust = (112f + s.nitroLevel * 9f) * (1.06f - speedRatio * 0.22f)
                speed = (speed + (nitroThrust + slopeGravityMphS * 0.45f) * rawDt).coerceAtMost(maxSedanSpeed)
                shakeAmp = max(shakeAmp, 0.042f)
            } else {
                when {
                    effectiveBrake -> {
                        val absGripScale = (0.72f + surfaceGrip * 0.30f).coerceIn(0.65f, 1.16f)
                        speed = (speed - (brakeDecel * absGripScale + aeroDragMphS * 0.6f) * rawDt).coerceAtLeast(minBrakeSpeed)
                    }
                    effectiveGas -> {
                        val driveAccel = accelRate * gearTorqueMult * rpmBand * shiftTorqueCut * (1.04f - speedRatio * 0.18f)
                        val draftPull = if (draftingHeavyTruck) 14f else if (drafting) 7f else 0f
                        speed = (speed + (driveAccel + draftPull + slopeGravityMphS - aeroDragMphS * 0.28f) * rawDt).coerceAtMost(maxSedanSpeed)
                    }
                    speed < cruiseSpeedMph -> {
                        speed = (speed + (38f + slopeGravityMphS * 0.5f) * rawDt).coerceAtMost(cruiseSpeedMph)
                    }
                    else -> {
                        val rollingAndEngineBrake = if (speed > baseMaxSpeed + 1f) 18f else 12f
                        speed = (speed - (rollingAndEngineBrake + aeroDragMphS * 0.85f - slopeGravityMphS * 0.6f) * rawDt).coerceAtLeast(cruiseSpeedMph)
                    }
                }
            }
            val launchCap = if (countdownTimer > 0.25f) 8f else maxSedanSpeed
            speed = speed.coerceIn(0f, launchCap)
            val accelG = ((speed - prevSpeed) / rawDt.coerceAtLeast(0.005f)) / 95f

            // Weight transfer pitch (rear squat on gas/nitro/upshift, nose dive on brake)
            val shiftKick = if (shiftCutTimer > 0f) -0.22f else 0f
            val desiredPitch = (accelG * 0.92f + shiftKick + if (isNitro) 0.55f else if (effectiveGas) 0.30f else if (effectiveBrake && speed > 18f) -0.84f else 0f).coerceIn(-1f, 1f)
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
                playerVy -= 15.8f * bike.gravityMult * rawDt
                playerY += playerVy * rawDt
                if (playerY <= 0f) {
                    val hardLand = abs(playerVy)
                    playerY = 0f
                    playerVy = 0f
                    if (hardLand > 2.0f) {
                        suspVel -= hardLand * 0.52f // compress suspension realistically on landing!
                        shakeAmp = max(shakeAmp, (hardLand * 0.048f).coerceAtMost(0.20f))
                        pitch = -0.48f
                        if (effectiveGas && hardLand < 7.2f) {
                            speed = (speed + 3.5f).coerceAtMost(topSpeed + 28f)
                        }
                        emitSparks(0.5f, 0.80f, 6, Color(0xFFFFD54F))
                        sfx.playSuspensionLand((hardLand / 5.5f).coerceIn(0.40f, 1.10f))
                    }
                }
            }

            // Smooth suspension spring-damper physics + sharp-turn red/white apex rumble curb vibration!
            val onApexCurb = playerY <= 0.05f && abs(seg.curve) > 2.65f &&
                ((seg.curve > 0f && playerX < -0.74f) || (seg.curve < 0f && playerX > 0.74f))
            val roadBump = when {
                playerY > 0.05f -> 0f
                onApexCurb && speed > 36f -> kotlin.math.sin(playerZ * 2.6f) * 0.022f
                offRoad && speed > 40f -> kotlin.math.sin(playerZ * 1.1f) * 0.016f
                seg.onBridge && (playerZ % 20f) < 1.2f -> -0.014f
                else -> 0f
            }
            if (onApexCurb && speed > 50f) {
                shakeAmp = max(shakeAmp, 0.024f)
            }
            val suspTarget = roadBump + pitch * 0.022f
            suspVel += ((suspTarget - suspOffset) * 62f - suspVel * 11.8f) * rawDt
            suspOffset = (suspOffset + suspVel * rawDt).coerceIn(-0.085f, 0.085f)

            // 4. Arcade-Sim Drift, Slip-Angle & Chassis Yaw Rotation Physics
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
            val grounded = playerY <= 0.05f
            val isHandbrakeDrift = grounded && effectiveBrake && abs(targetSteer) > 0.18f && speed > 32f
            val isPowerSlide = grounded && abs(targetSteer) > 0.56f && (abs(seg.curve) > 0.36f || abs(driftSlipRad) > 0.10f || oilSlipTimer > 0f) && speed > 52f
            val isTrailBraking = isHandbrakeDrift && speed > 50f
            val trailTurnInMult = if (isTrailBraking) 1.28f else 1.0f

            // Progressive steering poise at high speed so car feels lively, tactile, and controllable
            val gyroScale = (1.18f - speedNorm * 0.24f).coerceIn(0.72f, 1.18f)
            val desiredLean = (targetSteer * (if (isHandbrakeDrift || isPowerSlide) 1.0f else 0.94f)).coerceIn(-1f, 1f)
            val leanSpring = 52f * handling * gyroScale * trailTurnInMult
            val leanDamp = 2.0f * sqrt(leanSpring)
            leanVel += ((desiredLean - lean) * leanSpring - leanVel * leanDamp) * rawDt
            lean = (lean + leanVel * rawDt).coerceIn(-1.0f, 1.0f)
            if (targetSteer == 0f && abs(lean) < 0.01f && abs(leanVel) < 0.08f) {
                lean = 0f
                leanVel = 0f
            }

            // Rear traction break & slip-angle drift model (swings tail out cleanly up to ~30 deg!)
            val oilSlipFactor = if (oilSlipTimer > 0f) 1.45f else 1.0f
            val wetSlipFactor = if (curTrack.biome.wetAsphalt) 1.18f else 1.0f
            val curveCentrifugal = seg.curve * 0.16f * speedNorm * speedNorm
            val targetSlipRad = when {
                !grounded -> driftSlipRad * 0.96f
                isHandbrakeDrift -> (-targetSteer * 0.46f * oilSlipFactor * wetSlipFactor).coerceIn(-0.56f, 0.56f)
                isPowerSlide -> (-targetSteer * 0.34f * oilSlipFactor * wetSlipFactor - curveCentrifugal * 0.18f).coerceIn(-0.52f, 0.52f)
                else -> 0f
            }
            val slipEngageRate = if (abs(targetSlipRad) > abs(driftSlipRad)) 6.2f else 5.2f * tireGripMult.coerceIn(0.8f, 1.4f)
            driftSlipRad += (targetSlipRad - driftSlipRad) * min(1f, rawDt * slipEngageRate)
            if (abs(targetSlipRad) < 0.01f && abs(driftSlipRad) < 0.008f) {
                driftSlipRad = 0f
            }
            isDriftingNow = grounded && abs(driftSlipRad) > 0.11f && speed > 30f

            // Chassis heading yaw combines steering turn-in angle + rear drift slip angle + damped yaw impulse
            val turnInYaw = -lean * (0.14f + 0.06f * speedNorm.coerceAtMost(1f))
            val desiredYaw = (turnInYaw + driftSlipRad * 0.92f).coerceIn(-0.58f, 0.58f)
            val yawSpring = if (isDriftingNow) 26f else 38f
            val yawDamp = 2.0f * sqrt(yawSpring) * 0.88f
            playerYawRate += ((desiredYaw - playerYawRad) * yawSpring - playerYawRate * yawDamp) * rawDt
            playerYawRad = (playerYawRad + playerYawRate * rawDt).coerceIn(-0.66f, 0.66f)
            if (targetSteer == 0f && abs(driftSlipRad) < 0.01f && abs(playerYawRad) < 0.008f && abs(playerYawRate) < 0.04f) {
                playerYawRad = 0f
                playerYawRate = 0f
            }

            // Combined traction-circle load & lateral velocity with natural drift momentum
            val rawLatDemand = abs(lean) * 0.92f + abs(curveCentrifugal) * 0.90f + abs(driftSlipRad) * 0.85f
            val rawLongDemand = abs(accelG) * 0.65f + (if (effectiveBrake && speed > 45f) 0.62f else 0f)
            gripLoad = (sqrt(rawLatDemand * rawLatDemand + rawLongDemand * rawLongDemand) / surfaceGrip).coerceIn(0f, 1.35f)

            val overLimit = (gripLoad - 0.90f).coerceAtLeast(0f)
            val effectiveGrip = if (!grounded) 0.24f else (surfaceGrip * (1f - overLimit * 0.22f) * (if (isDriftingNow) 0.84f else 1f)).coerceIn(0.42f, 1.15f)
            val maxLatSpeed = (2.55f + (speed / 210f) * 0.55f) * handling * (if (isDriftingNow) 1.24f else 1f)
            val targetLatVel = (lean * maxLatSpeed - curveCentrifugal * (1f - abs(targetSteer) * 0.35f))
            val latResponse = if (offRoad) 6.5f else if (isDriftingNow) 7.4f else if (targetSteer == 0f) 13.5f else 12.2f
            lateralVel += (targetLatVel - lateralVel) * min(1f, rawDt * latResponse * effectiveGrip)
            playerX += lateralVel * rawDt

            // Realistic sideways speed scrub during deep drifts (rewards clean exit counter-steer!)
            if (isDriftingNow && !isNitro) {
                val scrub = (abs(driftSlipRad) * 0.14f).coerceAtMost(0.10f)
                speed = (speed * (1f - scrub * rawDt)).coerceAtLeast(22f)
            }

            // Subtle tire-limit vibration
            val targetWobble = if (grounded && (overLimit > 0.32f || isDriftingNow) && speed > 90f) {
                ((overLimit * 0.14f) + (if (isDriftingNow) 0.06f else 0f)).coerceAtMost(0.22f)
            } else 0f
            wobbleAmp += (targetWobble - wobbleAmp) * min(1f, rawDt * 6.0f)

            // Combined tire slip ratio spikes cleanly during drifts & trail-braking (drives rear smoke & screech!)
            val driftSlipRatio = (abs(driftSlipRad) / 0.42f).coerceIn(0f, 1f)
            val trailSlipBonus = if (isTrailBraking) 0.28f else 0f
            val slipDemand = max(
                driftSlipRatio,
                ((gripLoad - 0.58f) * 1.1f + (if (offRoad && speed > 45f) 0.40f else 0f) + abs(lean - desiredLean) * 0.35f + trailSlipBonus)
            ).coerceIn(0f, 1f)
            tireSlip += (slipDemand - tireSlip) * min(1f, rawDt * 9.0f)

            // Drift-Charge: real sideways drifts charge up a juicy DRIFT BURST exit boost & cash bonus!
            if (isDriftingNow && !offRoad) {
                driftCharge = (driftCharge + rawDt * (0.62f + driftSlipRatio * 0.72f)).coerceAtMost(1f)
                if (driftCharge >= 1f) {
                    driftCharge = 0f
                    val driftBonus = (45 * oddsMultiplier).toInt()
                    raceCash += driftBonus
                    speed = (speed + 10.5f).coerceAtMost(topSpeed + 22f)
                    sfx.playSlipstreamPass()
                    emitSparks(0.5f + (if (driftSlipRad > 0f) -0.06f else 0.06f), 0.78f, 6, Color(0xFFE8741E))
                    emitPopup("DRIFT BURST!", "+$$driftBonus", Color(0xFFE5B23A))
                }
            } else if (grounded && !offRoad && abs(lean) > 0.68f && speed > 72f && abs(seg.curve) > 0.45f) {
                driftCharge = (driftCharge + rawDt * 0.42f).coerceAtMost(1f)
            } else {
                driftCharge = (driftCharge - rawDt * 0.46f).coerceAtLeast(0f)
            }

            // Strictly clamped lateral bounds so player sedan NEVER overlaps concrete Jersey barriers
            if (playerX <= minLaneBoundX || playerX >= maxLaneBoundX) {
                val sideSign = if (playerX >= maxLaneBoundX) 1f else -1f
                val hardScrape = abs(lateralVel) > 0.42f
                playerX = playerX.coerceIn(minLaneBoundX, maxLaneBoundX)
                if (lateralVel * sideSign > 0f) lateralVel = -sideSign * 0.25f
                if (hardScrape) {
                    playerYawRate += sideSign * 1.15f
                }
                speed = (speed * (1f - 0.10f * rawDt)).coerceAtLeast(24f)
                isScrapingRail = hardScrape
                shakeAmp = max(shakeAmp, if (hardScrape) 0.055f else 0.025f)
                emitSparks(0.5f + sideSign * 0.08f, 0.76f, 2, Color(0xFFFFD166))
                if (hardScrape && speed > 45f && invulnTimer <= 0f) {
                    scrapeDmgAccum += rawDt * 4.5f
                    if (scrapeDmgAccum >= 1f) {
                        val dmgPts = scrapeDmgAccum.toInt().coerceAtMost(2)
                        scrapeDmgAccum -= dmgPts
                        hp = (hp - dmgPts).coerceAtLeast(0)
                        invulnTimer = 0.55f
                        damageFlashAlpha = max(damageFlashAlpha, 0.26f)
                        hitSideFlash = sideSign.toInt()
                        if (hp <= 0 && !wreckSlowMo) {
                            wreckSlowMo = true
                            wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
                            sfx.playWreckedClosure()
                        }
                    }
                }
            } else {
                scrapeDmgAccum = 0f
            }
        }

        // Slipstream slingshot pass boost & cash burst when pulling out cleanly from a draft!
        if (prevDrafting && !drafting && (speed > 75f || draftCharge >= 0.30f) && crashTimer <= 0f && !wreckSlowMo && !bustedSlowMo) {
            val wasTruck = prevDraftingHeavyTruck
            val slingBonus = ((if (wasTruck) 65 else 35) * oddsMultiplier).toInt()
            val nitroGain = if (wasTruck) 0.10f else 0.06f
            val speedKick = if (wasTruck) 11f else 7.5f
            raceCash += slingBonus
            nitroFuel = (nitroFuel + nitroGain).coerceIn(0f, 1f)
            speed = (speed + speedKick).coerceAtMost(topSpeed + 46f)
            sfx.playSlipstreamPass()
            emitSparks(0.5f, 0.76f, if (wasTruck) 8 else 5, if (wasTruck) Color(0xFFFACC15) else Color(0xFF53A9DB))
            emitPopup(
                if (wasTruck) "TRUCK SLINGSHOT!" else "SLINGSHOT!",
                "+$$slingBonus • +${(nitroGain * 100f).toInt()}% NITRO",
                if (wasTruck) Color(0xFFFACC15) else Color(0xFF2FB377)
            )
            draftCharge = 0f
        }
        prevDrafting = drafting
        prevDraftingHeavyTruck = draftingHeavyTruck

        // Real physical distance advance (scaled cleanly when taking a shorter shortcut branch!)
        val metersPerSec = speed * 0.44704f
        val branchProgressMult = if (activeBranchSpec != null) {
            (1f / activeBranchSpec.lengthFactor.coerceIn(0.75f, 1.10f))
        } else 1.0f
        playerZ += metersPerSec * branchProgressMult * rawDt
        if (speed.toInt() > raceTopSpeedMph) raceTopSpeedMph = speed.toInt()
        if (speed.toInt() > topSpeedEver) topSpeedEver = speed.toInt()
        val skyOffset = s.skyOffset - seg.curve * (speed / 160f) * rawDt * 0.72f
        var comboTimer = (s.comboTimer - rawDt).coerceAtLeast(0f)
        var comboCount = if (comboTimer > 0f) s.comboCount else 0

        // Horn warning for oncoming cars or wandering cattle looming directly ahead
        if (hornCooldown <= 0f && crashTimer <= 0f && speed > 65f) {
            val carDanger = simTraffic.any { t ->
                val dz = t.z - playerZ
                (t.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || t.branch == activeBranch) &&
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

        // Hard braking tire screech audio (throttled so it sounds crisp without clipping)
        if (tireScreechCooldown > 0f) tireScreechCooldown = (tireScreechCooldown - rawDt).coerceAtLeast(0f)
        if (effectiveBrake && speed > 44f && tireScreechCooldown <= 0f) {
            tireScreechCooldown = 0.75f
            sfx.playTireScreech(pan = (lean * 0.35f).coerceIn(-0.4f, 0.4f))
        }
        // Tick turn-signal relay blink (1.6Hz automotive cadence) & PIP/stamp timers
        if (activeSignal != SignalDirection.NONE) {
            signalBlinkTimer += rawDt
            if (signalBlinkTimer >= 0.36f) {
                signalBlinkTimer -= 0.36f
                signalBlinkOn = !signalBlinkOn
                sfx.playSignalTick(signalBlinkOn)
            }
        } else {
            signalBlinkTimer = 0f
            signalBlinkOn = false
        }
        reactionPip = reactionPip?.let { p ->
            val rem = p.remainingSec - rawDt
            if (rem <= 0f) null else p.copy(remainingSec = rem)
        }
        exitStamp = exitStamp?.let { st ->
            val rem = st.remainingSec - rawDt
            if (rem <= 0f) null else st.copy(remainingSec = rem)
        }

        // Update Exit / Bypass Loop Tension Countdown & immediate <= 0m resolution
        var exitDistM = 0
        exitObjective?.let { ex ->
            val distToExit = ex.exitZ - playerZ
            if (distToExit <= 0f) {
                val inExitLane = if (ex.isRightSide) playerX > 0.72f else playerX < -0.72f
                val quality = when {
                    !inExitLane -> MergeQuality.MISSED_EXIT
                    (raceTime - lastBaitTimeSec < 5.0f) || (raceTime - lastCrashTimeSec < 4.0f) -> MergeQuality.AGGRESSIVE_CUT
                    else -> MergeQuality.CLEAN_MERGE
                }
                val cashDelta = (quality.bonusCash * oddsMultiplier).toInt()
                if (quality == MergeQuality.MISSED_EXIT) {
                    exitsMissed++
                    comboCount = 0
                    raceCash = (raceCash + cashDelta).coerceAtLeast(0)
                    rerouteTimer = GameConstants.REROUTE_BANNER_SEC
                    sfx.playGpsReroute()
                    sfx.playExitResult(false)
                    emitPopup("REROUTING...", "$cashDelta", quality.accent)
                    pushBanner("REROUTING...", "MISSED BYPASS • STAY ON LOOP", quality.accent, 1.60f)
                } else {
                    exitsCleared++
                    shortcutsTaken++
                    comboCount = (comboCount + 1).coerceAtMost(9)
                    comboTimer = 6.0f
                    val bypassBonus = 150
                    raceCash += cashDelta + bypassBonus
                    lapTimeCreditSec += 3.5f
                    bypassSurgeTimer = 2.4f
                    postExitMergeTimer = 1.6f
                    postExitMergeSide = if (ex.isRightSide) 1 else -1
                    sfx.playExitResult(true)
                    val headline = if (comboCount >= 2) {
                        "BYPASS LOOP! STREAK x$comboCount"
                    } else {
                        "EXIT COMPLETED / CLEAN MERGE!"
                    }
                    emitPopup(headline, "+$${cashDelta + bypassBonus} • -3.5s", quality.accent)
                    pushBanner(headline, "+$${cashDelta + bypassBonus} • ${ex.exitName}", quality.accent, 2.0f)
                }
                exitStamp = ExitResultStamp(quality, ex.exitName, cashDelta, 2.0f)
                signalTrapBus.emit(
                    SignalTrapEvent.OnExitResult(
                        success = quality != MergeQuality.MISSED_EXIT,
                        rating = quality,
                        exitName = ex.exitName,
                        cashDelta = cashDelta
                    )
                )
                lastSignalSideCue = null
                exitSequenceIdx++
                exitObjective = SignalTrapAiEngine.buildNextExit(
                    currentZ = playerZ,
                    trackLength = curTrack.lengthMeters,
                    isLeftHandTraffic = curTrack.isLeftHandTraffic,
                    sequenceIdx = exitSequenceIdx,
                    config = signalTrapConfig.copy(exitIntervalMinM = 445f, exitIntervalMaxM = 455f)
                )
                exitDistM = exitObjective?.let { nextEx -> (nextEx.exitZ - playerZ).toInt().coerceAtLeast(1) } ?: 0
            } else {
                exitDistM = distToExit.toInt().coerceAtLeast(1)
                if (distToExit <= 510f) {
                    val milestone = when {
                        distToExit <= 55f -> 50
                        distToExit <= 205f -> 200
                        distToExit <= 505f -> 500
                        else -> ex.lastAnnouncedMilestoneM
                    }
                    if (milestone < ex.lastAnnouncedMilestoneM) {
                        val sideWord = if (ex.isRightSide) "RIGHT" else "LEFT"
                        exitObjective = ex.copy(lastAnnouncedMilestoneM = milestone)
                        lastSignalSideCue = "EXIT ${ex.exitNumber} ON $sideWord"
                        signalTrapBus.emit(
                            SignalTrapEvent.OnExitApproaching(
                                distanceMeters = distToExit,
                                exitLaneIndex = ex.exitLaneIndex,
                                exitName = ex.exitName,
                                isRightSide = ex.isRightSide
                            )
                        )
                        if (milestone == 200) {
                            pushBanner("EXIT ${ex.exitNumber} • ${milestone}M", "MERGE $sideWord • ${ex.exitName}", Color(0xFF4ADE80), 1.15f)
                        } else if (milestone == 50) {
                            pushBanner("EXIT NOW!", ex.exitName, Color(0xFFE3F24A), 0.90f)
                        }
                    }
                }
            }
        }

        val activeBlockersNow = trafficPool.stepAll(
            dt = rawDt,
            playerX = playerX,
            playerZ = playerZ,
            playerSpeedMph = speed,
            playerBraking = effectiveBrake,
            playerSignal = activeSignal,
            signalJustCancelled = signalJustCancelled,
            track = curTrack,
            config = signalTrapConfig,
            exitObjective = exitObjective,
            playerY = playerY,
            onVaultOver = { vaulted ->
                val bonus = 120
                raceCash += bonus
                raceNearMisses++
                nitroFuel = (nitroFuel + 0.09f).coerceIn(0f, 1f)
                sfx.playSlipstreamPass()
                emitSparks(0.5f, 0.72f, 10, Color(0xFF4BE3FF))
                emitPopup("CAR VAULT!", "+$$bonus • AIR CLEAR", Color(0xFF4BE3FF))
                pushBanner("VAULTED!", "CLEARED ${vaulted.kind.name.replace('_', ' ')}", Color(0xFF4BE3FF), 1.0f)
            },
            onEngaged = { engaged ->
                handlePettyBlockEngaged(engaged, playerX)
            },
            onBaited = { baited ->
                baitedCount++
                lastBaitTimeSec = raceTime
                val baitCash = (MergeQuality.BAITED_ESCAPE.bonusCash * oddsMultiplier).toInt()
                raceCash += baitCash
                comboCount = (comboCount + 1).coerceAtMost(9)
                comboTimer = 4.5f
                sfx.playBaitedWhoosh(((baited.x - playerX) * 1.2f).coerceIn(-0.8f, 0.8f))
                reactionPip = PettyReactionPip(
                    aiVehicleId = baited.id,
                    driverLine = SignalTrapAiEngine.pickBaitLine(baited.id),
                    isBaited = true,
                    remainingSec = signalTrapConfig.pipDurationSec,
                    maxSec = signalTrapConfig.pipDurationSec,
                    carColor = baited.color,
                    kind = baited.kind
                )
                signalTrapBus.emit(
                    SignalTrapEvent.OnPettyBlockEngaged(
                        aiVehicleId = baited.id,
                        carColor = baited.color,
                        kind = baited.kind,
                        isBaited = true
                    )
                )
                emitPopup("BAITED!", "+$$baitCash", Color(0xFF22D3EE))
            },
            onCollision = { car, pushSide ->
                val isPettyTarget = car.pettyEngagedOnce || car.aiState == PettyAiState.WRECKED
                val nearExit = exitObjective != null && (exitObjective!!.exitZ - playerZ) in 0f..350f
                val pan = ((car.x - playerX) * 1.4f).coerceIn(-0.9f, 0.9f)
                lastCrashTimeSec = raceTime
                signalTrapBus.emit(
                    SignalTrapEvent.OnVehicleCollision(
                        x = car.x,
                        z = car.z,
                        impulse = (speed / 100f).coerceIn(0.6f, 1.8f),
                        isWreck = true
                    )
                )
                val massRatio = when (car.kind) {
                    TrafficKind.HEAVY_TRUCK -> 1.45f
                    TrafficKind.VAN -> 1.22f
                    TrafficKind.SUV, TrafficKind.PICKUP -> 1.14f
                    else -> 0.94f
                }
                val isSideSwipe = abs(playerX - car.x) >= 0.11f || abs(lateralVel) >= 0.30f || isNitro || isPettyTarget
                val selfDmg = if (isSideSwipe) {
                    val base = if (isNitro) 1 else (2 + (speed / 72f).toInt()).coerceIn(1, GameConstants.SIDE_SWIPE_SELF_DAMAGE_MAX)
                    (base * massRatio).toInt().coerceIn(1, 14)
                } else {
                    val relSpd = (speed - car.speed).coerceAtLeast(10f)
                    val momentumLoss = (relSpd * 0.34f * massRatio).coerceIn(8f, 44f)
                    speed = (speed - momentumLoss).coerceAtLeast(20f)
                    (5 + (relSpd * 0.22f * massRatio).toInt()).coerceIn(6, 26)
                }
                val koCash = if (nearExit) 500 else if (isPettyTarget) 250 else 150
                val koHeadline = if (nearExit) "EXIT SAVED +$koCash" else "SIGNAL DENIED +$koCash"
                raceCash += koCash
                raceTakedowns++
                totalTakedowns++
                heatScore = (heatScore + (if (isPettyTarget) 0.38f else 0.30f)).coerceAtMost(3.4f)
                if (!s.calmMode) hitStopTimer = 0.042f
                shakeAmp = max(shakeAmp, (if (isSideSwipe) 0.34f else 0.56f) * massRatio.coerceAtMost(1.25f))
                lateralVel += pushSide * (if (isSideSwipe) 0.48f else 0.32f) * massRatio
                playerYawRate += -pushSide * 1.9f * massRatio
                impactRollVel += pushSide * 8.5f * massRatio
                emitSparks(0.5f + (car.x - playerX) * 0.26f, 0.70f, 22, Color(0xFFFF8826))
                sfx.playCollisionImpact(
                    severity = if (isSideSwipe) 0.65f else 0.96f,
                    isTakedown = false,
                    pan = pan
                )
                emitPopup(koHeadline, if (isPettyTarget) "BLOCKER SPUN!" else "SIDE-SWIPE!", Color(0xFFF59E0B))
                pushBanner(koHeadline, if (nearExit) "PATH TO EXIT CLEARED!" else "PETTY BLOCKER SPUN OUT!", Color(0xFFF59E0B), 1.15f)
                if (invulnTimer <= 0f && !wreckSlowMo && !bustedSlowMo) {
                    hp = (hp - selfDmg).coerceAtLeast(0)
                    invulnTimer = 1.15f
                    damageFlashAlpha = max(damageFlashAlpha, if (isSideSwipe) 0.32f else 0.68f)
                    hitSideFlash = if (pan < 0f) -1 else 1
                    if (hp <= 0) {
                        wreckSlowMo = true
                        wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
                        sfx.playWreckedClosure()
                    }
                }
            },
            onNearMiss = { car ->
                raceNearMisses++
                comboCount = (comboCount + 1).coerceAtMost(9)
                comboTimer = 4.2f
                val isTruck = car.kind == TrafficKind.HEAVY_TRUCK
                val baseCash = if (isTruck) 60 else 30
                val comboMult = 1f + (comboCount - 1) * 0.15f
                val missCash = (baseCash * comboMult * oddsMultiplier).toInt()
                val nitroGain = if (isTruck) 0.10f else 0.07f
                raceCash += missCash
                nitroFuel = (nitroFuel + nitroGain).coerceIn(0f, 1f)
                if (speed > 120f && !s.calmMode && slowMoTimer < 0.12f) {
                    slowMoTimer = 0.18f
                    shakeAmp = max(shakeAmp, 0.10f)
                }
                sfx.playRashNearMiss(pan = ((car.x - playerX) * 1.6f).coerceIn(-0.95f, 0.95f))
                emitPopup(
                    if (isTruck) "RIG PASS!" else "NEAR MISS",
                    "+$$missCash • +${(nitroGain * 100f).toInt()}% NITRO",
                    if (isTruck) Color(0xFFFACC15) else Color(0xFF5EE8FF)
                )
            }
        )
        val trafficSnap = trafficPool.currentList()
        signalJustCancelled = false

        // ── Live Creative Road Hazards & Set-Piece Impediments ──
        var upcomingHazardLabel: String? = null
        var upcomingHazardDist = Float.MAX_VALUE
        var upcomingHazardColor = Color(0xFFFFB74D)
        for (hi in simHazards.indices) {
            var hz = simHazards[hi]
            val dz = hz.z - playerZ
            if (dz < -20f || dz > 260f) continue
            val sameBranch = hz.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || hz.branch == activeBranch

            // Animate crossing hazards (cattle, pedestrians, dog packs)
            if (hz.vx != 0f && !hz.triggered) {
                var nx = hz.x + hz.vx * rawDt
                var nvx = hz.vx
                if (nx > 0.88f) { nx = 0.88f; nvx = -abs(nvx) }
                if (nx < -0.88f) { nx = -0.88f; nvx = abs(nvx) }
                hz = hz.copy(x = nx, vx = nvx)
            }
            if (hz.kind == RoadHazardKind.TRAFFIC_SIGNAL) {
                val nextPhase = (hz.signalPhase + rawDt) % 10f
                hz = hz.copy(signalPhase = nextPhase)
            }

            if (sameBranch && !hz.triggered && dz in 10f..115f && dz < upcomingHazardDist) {
                val label = when (hz.kind) {
                    RoadHazardKind.STUNT_RAMP -> "STUNT RAMP"
                    RoadHazardKind.BARRICADE -> "BARRICADE"
                    RoadHazardKind.CHICANE_GATE -> "CHICANE GATE"
                    RoadHazardKind.SPIKE_STRIP -> "SPIKE STRIP"
                    RoadHazardKind.LANDSLIDE -> "BOULDERS"
                    RoadHazardKind.OIL_SLICK -> "OIL SLICK"
                    RoadHazardKind.WATER_PUDDLE -> "WATER POOL"
                    RoadHazardKind.SPEED_BREAKER -> "SPEED BUMP"
                    RoadHazardKind.ROADWORK_ZONE -> "ROADWORK"
                    RoadHazardKind.CATTLE -> "CROSSING"
                    RoadHazardKind.DOG_PACK -> "DOGS AHEAD"
                    RoadHazardKind.PEDESTRIAN -> "PEDESTRIAN"
                    RoadHazardKind.POTHOLE -> "POTHOLE"
                    RoadHazardKind.TRAFFIC_SIGNAL -> "SIGNAL TRAP"
                }
                val col = when (hz.kind) {
                    RoadHazardKind.STUNT_RAMP -> Color(0xFF4BE3FF)
                    RoadHazardKind.OIL_SLICK -> Color(0xFFA78BFA)
                    RoadHazardKind.WATER_PUDDLE -> Color(0xFF38BDF8)
                    RoadHazardKind.SPIKE_STRIP, RoadHazardKind.BARRICADE, RoadHazardKind.CHICANE_GATE -> Color(0xFFF43F5E)
                    else -> Color(0xFFFACC15)
                }
                upcomingHazardDist = dz
                upcomingHazardLabel = label
                upcomingHazardColor = col
            }

            // Player collision checks (jumping > 0.72m safely clears road impediments!)
            if (sameBranch && !hz.triggered && countdownTimer <= 0f && !wreckSlowMo && !bustedSlowMo && dz in -2.6f..3.6f) {
                val hitHalfW = when (hz.kind) {
                    RoadHazardKind.SPEED_BREAKER, RoadHazardKind.TRAFFIC_SIGNAL -> 1.1f
                    RoadHazardKind.SPIKE_STRIP -> 0.44f
                    RoadHazardKind.STUNT_RAMP -> 0.34f
                    RoadHazardKind.CHICANE_GATE -> 0.36f
                    RoadHazardKind.BARRICADE, RoadHazardKind.ROADWORK_ZONE -> 0.34f
                    RoadHazardKind.OIL_SLICK, RoadHazardKind.WATER_PUDDLE -> 0.36f
                    RoadHazardKind.LANDSLIDE -> 0.32f
                    else -> 0.28f
                }
                if (abs(playerX - hz.x) <= hitHalfW) {
                    when (hz.kind) {
                        RoadHazardKind.STUNT_RAMP -> {
                            hz = hz.copy(triggered = true)
                            playerVy = ((5.2f + speed / 50f).coerceIn(5.2f, 8.8f) * cachedBike.jumpMult)
                            pitch = 0.55f
                            nitroFuel = (nitroFuel + 0.08f).coerceAtMost(1f)
                            val bonus = 60
                            raceCash += bonus
                            sfx.playSuspensionLand(0.65f)
                            emitSparks(0.5f, 0.80f, 8, Color(0xFF4BE3FF))
                            emitPopup("STUNT LAUNCH!", "+$$bonus • AIRTIME", Color(0xFF4BE3FF))
                            pushBanner("AIR LAUNCH!", "CLEAR IMPEDIMENTS OVERHEAD", Color(0xFF4BE3FF), 0.95f)
                        }
                        RoadHazardKind.OIL_SLICK -> {
                            if (playerY <= 0.45f) {
                                hz = hz.copy(triggered = true)
                                oilSlipTimer = 1.65f
                                tireSlip = 0.92f
                                lateralVel += (if (lean >= 0f) -1f else 1f) * 0.55f
                                shakeAmp = max(shakeAmp, 0.08f)
                                sfx.playTireScreech(pan = (playerX * 0.35f).coerceIn(-0.4f, 0.4f))
                                emitPopup("OIL SLIP!", "LOW GRIP", Color(0xFFA78BFA))
                            }
                        }
                        RoadHazardKind.WATER_PUDDLE -> {
                            if (playerY <= 0.45f) {
                                hz = hz.copy(triggered = true)
                                waterSplashTimer = 0.75f
                                speed = (speed * 0.92f).coerceAtLeast(24f)
                                emitSparks(0.5f, 0.82f, 6, Color(0xFF38BDF8))
                                emitPopup("AQUAPLANE!", "HYDRO SPLASH", Color(0xFF38BDF8))
                            }
                        }
                        RoadHazardKind.SPEED_BREAKER -> {
                            if (playerY <= 0.45f) {
                                hz = hz.copy(triggered = true)
                                suspVel += 1.05f
                                pitch = 0.28f
                                if (speed > 95f) {
                                    playerVy = max(playerVy, 2.2f)
                                    speed = (speed * 0.94f).coerceAtLeast(28f)
                                }
                                shakeAmp = max(shakeAmp, 0.09f)
                                sfx.playSuspensionLand(0.5f)
                            }
                        }
                        RoadHazardKind.POTHOLE -> {
                            if (playerY <= 0.35f) {
                                hz = hz.copy(triggered = true)
                                suspVel -= 1.25f
                                speed = (speed * 0.92f).coerceAtLeast(24f)
                                shakeAmp = max(shakeAmp, 0.14f)
                                if (invulnTimer <= 0f) {
                                    hp = (hp - (4 * diff.damageMult).toInt().coerceAtLeast(2)).coerceAtLeast(0)
                                    invulnTimer = 0.45f
                                    damageFlashAlpha = max(damageFlashAlpha, 0.24f)
                                }
                            }
                        }
                        RoadHazardKind.SPIKE_STRIP -> {
                            if (playerY <= 0.55f) {
                                hz = hz.copy(triggered = true)
                                oilSlipTimer = 1.9f
                                speed = (speed * 0.76f).coerceAtLeast(22f)
                                shakeAmp = max(shakeAmp, 0.26f)
                                emitSparks(0.5f, 0.78f, 14, Color(0xFFF43F5E))
                                sfx.playTireScreech(pan = 0f)
                                if (invulnTimer <= 0f) {
                                    val dmg = (14 * diff.damageMult).toInt().coerceAtLeast(6)
                                    hp = (hp - dmg).coerceAtLeast(0)
                                    invulnTimer = 0.85f
                                    damageFlashAlpha = max(damageFlashAlpha, 0.55f)
                                    emitPopup("SPIKE HIT!", "-$dmg HP • SHREDDED", Color(0xFFF43F5E))
                                }
                            }
                        }
                        RoadHazardKind.BARRICADE,
                        RoadHazardKind.CHICANE_GATE,
                        RoadHazardKind.LANDSLIDE,
                        RoadHazardKind.ROADWORK_ZONE,
                        RoadHazardKind.CATTLE,
                        RoadHazardKind.DOG_PACK,
                        RoadHazardKind.PEDESTRIAN -> {
                            if (playerY <= 0.72f) {
                                hz = hz.copy(triggered = true)
                                val pushDir = if (playerX >= hz.x) 1f else -1f
                                lateralVel += pushDir * 0.95f
                                impactRollVel += pushDir * 10f
                                speed = (speed * 0.78f).coerceAtLeast(22f)
                                shakeAmp = max(shakeAmp, 0.24f)
                                emitSparks(0.5f, 0.76f, 14, Color(0xFFFFB74D))
                                sfx.playRashPunch(pan = (pushDir * 0.3f))
                                if (invulnTimer <= 0f) {
                                    val baseDmg = when (hz.kind) {
                                        RoadHazardKind.LANDSLIDE, RoadHazardKind.CHICANE_GATE -> 13
                                        RoadHazardKind.BARRICADE, RoadHazardKind.ROADWORK_ZONE -> 10
                                        else -> 8
                                    }
                                    val dmg = (baseDmg * diff.damageMult).toInt().coerceAtLeast(4)
                                    hp = (hp - dmg).coerceAtLeast(0)
                                    invulnTimer = 0.80f
                                    damageFlashAlpha = max(damageFlashAlpha, 0.48f)
                                    emitPopup("IMPACT!", "-$dmg HP", Color(0xFFF43F5E))
                                }
                                if (hp <= 0 && !wreckSlowMo) {
                                    wreckSlowMo = true
                                    wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
                                    sfx.playWreckedClosure()
                                }
                            } else {
                                // Clean jump clear over hazard!
                                hz = hz.copy(triggered = true)
                                val clearBonus = 85
                                raceCash += clearBonus
                                emitPopup("CLEAN JUMP!", "+$$clearBonus", Color(0xFF4ADE80))
                            }
                        }
                        RoadHazardKind.TRAFFIC_SIGNAL -> Unit
                    }
                }
            }
            simHazards[hi] = hz
        }

        // Pooled 3D Powerups: Nitro Canisters + Health Repair Pills + Lose-Police Stealth Pills
        var maxPickupZ = playerZ + 95f
        for (i in simPickups.indices) {
            if (simPickups[i].z > maxPickupZ) maxPickupZ = simPickups[i].z
        }
        val lanes = GameConstants.LANE_CENTERS_NORM
        val hpFrac = hp.toFloat() / s.playerMaxHp.coerceAtLeast(1).toFloat()
        for (i in simPickups.indices) {
            var pk = simPickups[i]
            val dz = pk.z - playerZ
            if (pk.collected || dz < -16f) {
                val laneIdx = (pk.id + i + currentLap) % lanes.size
                val nextZ = max(playerZ + 115f, maxPickupZ + 98f + (pk.id % 3) * 28f)
                maxPickupZ = nextZ
                val nextKind = chooseNextPickupKind(i, hpFrac, heatLevel)
                pk = pk.copy(
                    x = lanes[laneIdx],
                    z = nextZ,
                    collected = false,
                    fuelValue = GameConstants.NITRO_PICKUP_REFILL,
                    healFraction = GameConstants.HEALTH_PICKUP_FRACTION,
                    kind = nextKind
                )
                pickupsDirty = true
            } else {
                var px = pk.x
                val dx = abs(playerX - px)
                if (dz in 0f..16f && dx < 0.44f && !wreckSlowMo && !bustedSlowMo) {
                    px += (playerX - px) * min(1f, rawDt * 8.2f)
                }
                if (dz in -4.6f..5.0f && abs(playerX - px) < 0.34f && !wreckSlowMo && !bustedSlowMo) {
                    when (pk.kind) {
                        PickupKind.NITRO -> {
                            val gain = pk.fuelValue
                            nitroFuel = (nitroFuel + gain).coerceIn(0f, 1f)
                            val pct = (gain * 100f).toInt()
                            val bonusCash = 50
                            raceCash += bonusCash
                            sfx.playNitroPickup()
                            emitSparks(0.5f + (px - playerX) * 0.25f, 0.72f, 14, Color(0xFF22D3EE))
                            emitPopup("NITRO +$pct%", "+$$bonusCash", Color(0xFF22D3EE))
                        }
                        PickupKind.HEALTH -> {
                            val healAmt = (s.playerMaxHp * pk.healFraction).toInt().coerceAtLeast(18)
                            hp = (hp + healAmt).coerceAtMost(s.playerMaxHp)
                            healFlashAlpha = 0.85f
                            damageFlashAlpha = 0f
                            val bonusCash = 50
                            raceCash += bonusCash
                            sfx.playHealthPickup()
                            emitSparks(0.5f + (px - playerX) * 0.25f, 0.72f, 16, Color(0xFF22C55E))
                            emitPopup("REPAIR +$healAmt HP", "+$$bonusCash", Color(0xFF4ADE80))
                            pushBanner("INTEGRITY RESTORED!", "+$healAmt HP • ARMOR PATCHED", Color(0xFF4ADE80), 1.15f)
                        }
                        PickupKind.LOSE_POLICE -> {
                            val clearedUnits = policePool.evadeActiveUnits()
                            val hadHeat = heatLevel > 0 || bustMeter > 0.05f || clearedUnits > 0
                            heatScore = 0f
                            heatLevel = 0
                            prevHeatLevel = 0
                            bustMeter = 0f
                            bustBeepTimer = 0f
                            bustedSlowMo = false
                            stealthGraceTimer = GameConstants.STEALTH_PILL_GRACE_SEC
                            val bonusCash = if (hadHeat) GameConstants.POLICE_EVADED_BONUS_CASH else 150
                            raceCash += bonusCash
                            sfx.playStealthPickup()
                            emitSparks(0.5f + (px - playerX) * 0.25f, 0.72f, 20, Color(0xFFFACC15))
                            emitPopup("POLICE LOST!", "+$$bonusCash • ${GameConstants.STEALTH_PILL_GRACE_SEC.toInt()}S STEALTH", Color(0xFFFACC15))
                            pushBanner(
                                if (hadHeat) "PURSUIT CLEARED!" else "STEALTH SHIELD!",
                                "HEAT RESET • ${GameConstants.STEALTH_PILL_GRACE_SEC.toInt()}S RADAR JAMMED",
                                Color(0xFFFACC15),
                                1.50f
                            )
                        }
                    }
                    val laneIdx = (pk.id + i + currentLap + 1) % lanes.size
                    val nextZ = max(playerZ + 120f, maxPickupZ + 102f + (pk.id % 3) * 28f)
                    maxPickupZ = nextZ
                    val nextKind = chooseNextPickupKind(i, hp.toFloat() / s.playerMaxHp.coerceAtLeast(1).toFloat(), heatLevel)
                    pk = pk.copy(
                        x = lanes[laneIdx],
                        z = nextZ,
                        collected = false,
                        fuelValue = GameConstants.NITRO_PICKUP_REFILL,
                        healFraction = GameConstants.HEALTH_PICKUP_FRACTION,
                        kind = nextKind
                    )
                    pickupsDirty = true
                } else if (px != pk.x) {
                    pk = pk.copy(x = px)
                    pickupsDirty = true
                }
            }
            simPickups[i] = pk
        }

        // Dispatch ambush events unused in Signal Trap
        activeCoincidence = null
        oddsMultiplier = 1.0f

        // Update gunfire warning & muzzle flash decay
        if (gunfireAlertTimer > 0f) gunfireAlertTimer = (gunfireAlertTimer - rawDt).coerceAtLeast(0f)
        if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - rawDt * 7.5f).coerceAtLeast(0f)

        // Update AI Rivals & Police Interceptors
        var copHeat = (heatScore / 3.0f).coerceIn(0f, 1f)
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

            // Truly independent autonomous racing AI — NO rubber-banding and NO player magnetizing!
            val dz = r.z - playerZ
            val tierFactor = curTrack.difficultyTier.coerceIn(1, 5) + diff.tier
            val bossBoost = if (r.isBoss) 8f else 0f
            val rRawSegIdx = (r.z / RashCatalog.segmentLengthMeters).toInt()
            val rSeg = simSegments[((rRawSegIdx % segCount) + segCount) % segCount]
            val cornerSlowMult = (1f - (abs(rSeg.curve) * 0.14f)).coerceIn(0.68f, 1.0f)
            val rivalRacePace = (r.baseSpeed + bossBoost) * cornerSlowMult
            val targetSpeed = when {
                r.isCop -> {
                    if (copHeat >= 0.22f || activeCoincidence?.kind == CoincidenceKind.COP_AMBUSH) {
                        val chaseBase = when {
                            dz < -18f -> speed + 34f * diff.copHeatMult
                            dz > 30f -> speed - 22f
                            else -> speed + 3f * diff.copHeatMult
                        }
                        val minCopSpd = if (speed < 75f) max(30f, speed * 0.92f) else 88f
                        val maxCopSpd = ((topSpeed + 26f) * diff.aiSpeedMult.coerceAtMost(1.25f)).coerceAtLeast(minCopSpd)
                        chaseBase.coerceIn(minCopSpd, maxCopSpd)
                    } else {
                        58f + (r.id % 3) * 5f
                    }
                }
                countdownTimer > 0f -> 0f
                else -> rivalRacePace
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

            val accelResp = if (countdownTimer > 0f) 4f else if (targetSpeed > r.speed) 0.72f else 2.2f
            val newSpeed = r.speed + (targetSpeed - r.speed) * min(1f, rawDt * accelResp)
            var newZ = r.z + newSpeed * 0.44704f * rGain * rawDt

            // Autonomous lane selection & overtaking around slower traffic/rivals (independent of player!)
            val allLanes = GameConstants.LANE_CENTERS_NORM
            val baseLaneIdx = (r.id + (if (rSeg.curve > 1.2f) 1 else if (rSeg.curve < -1.2f) -1 else 0)).mod(allLanes.size)
            var desiredX = allLanes[baseLaneIdx]
            val trafficAhead = trafficSnap.firstOrNull { t ->
                val gap = t.z - r.z
                gap in 2f..36f && abs(t.x - desiredX) < 0.28f
            }
            if (trafficAhead != null) {
                val clearLane = allLanes.firstOrNull { candX ->
                    trafficSnap.none { t -> abs(t.z - r.z) < 24f && abs(t.x - candX) < 0.28f }
                }
                if (clearLane != null) desiredX = clearLane
            }
            desiredX = desiredX.coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)
            var newX = r.x + r.vx * rawDt + (desiredX - r.x) * min(1f, rawDt * 2.2f)
            val newVx = r.vx * (1f - min(1f, rawDt * 6f))
            newX = newX.coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)

            // Rival slammed into traffic on same branch = instant TAKEDOWN!
            val hitTraffic = trafficSnap.any { t ->
                (t.branch == RouteBranch.MAIN || rBranch == RouteBranch.MAIN || t.branch == rBranch) &&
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
                    sfx.playRashTakedown(pan = ((r.x - playerX) * 1.2f).coerceIn(-0.85f, 0.85f))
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

            if (rSameBranch && crashTimer <= 0f && abs(dz) < 13f && abs(newX - playerX) < 0.66f) {
                if (telegraph > 0f) {
                    telegraph -= rawDt
                    if (telegraph <= 0f) {
                        swingAnim = 1f
                        swingSide = if (playerX >= newX) 1 else -1
                        val hitDmg = ((if (r.isCop) 14 else 10) * diff.damageMult).toInt().coerceAtLeast(5)
                        hp = (hp - hitDmg).coerceAtLeast(0)
                        val shoveDir = swingSide.toFloat()
                        lateralVel += shoveDir * (if (r.isCop) 0.92f else 0.68f)
                        leanVel += shoveDir * (if (r.isCop) 1.25f else 0.85f)
                        wobbleAmp = max(wobbleAmp, if (r.isCop) 0.34f else 0.24f)
                        impactRollVel += shoveDir * (if (r.isCop) 13f else 9.5f)
                        impactBlurAmt = max(impactBlurAmt, if (r.isCop) 0.56f else 0.40f)
                        hitSideFlash = if (newX < playerX) -1 else 1
                        impactFlashAlpha = max(impactFlashAlpha, if (r.isCop) 0.32f else 0.24f)
                        impactFlashColor = Color(0xFFFF3848)
                        shakeAmp = max(shakeAmp, if (r.isCop) 0.28f else 0.20f)
                        speed = (speed * (if (r.isCop) 0.94f else 0.96f)).coerceAtLeast(20f)
                        sfx.playRashPunch(pan = ((newX - playerX) * 1.3f).coerceIn(-0.85f, 0.85f))
                        emitSparks(0.5f + (if (newX < playerX) -0.18f else 0.18f), 0.72f, 12, Color(0xFFFFC107))
                        if (hp <= 0) {
                            crashTimer = 1.42f
                            raceCrashesCount++
                        }
                    }
                } else if (cd <= 0f && Random.nextFloat() < (if (r.isCop) 0.042f * curTrack.copAggressive.coerceAtLeast(0.6f) * diff.copHeatMult else 0.024f * curTrack.roadRageLevel * diff.copHeatMult)) {
                    telegraph = (if (r.isCop) 0.60f else (0.68f / curTrack.roadRageLevel.coerceIn(0.75f, 1.25f))) / diff.copHeatMult.coerceIn(0.75f, 1.35f)
                    cd = (if (r.isCop) 2.1f else (3.2f / curTrack.roadRageLevel.coerceIn(0.75f, 1.35f))) / diff.copHeatMult.coerceIn(0.75f, 1.40f)
                }
            } else {
                telegraph = 0f
            }

            // Gentle bike-to-bike rubbing sparks & lateral momentum exchange (only on same branch!)
            if (rSameBranch && crashTimer <= 0f && abs(dz) < 3.6f && abs(newX - playerX) < 0.30f) {
                val pushDir = if (playerX >= newX) 1f else -1f
                playerX = (playerX + pushDir * 0.09f).coerceIn(-1.12f, 1.12f)
                lateralVel += pushDir * 0.42f
                impactRollVel += pushDir * 5.2f
                wobbleAmp = max(wobbleAmp, 0.16f)
                newX = (newX - pushDir * 0.09f).coerceIn(-1.12f, 1.12f)
                emitSparks(0.5f, 0.72f, 4, Color(0xFFFFD54F))
                shakeAmp = max(shakeAmp, 0.08f)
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

        // ── Heat Level Accumulation, Police Interceptor Pool & BUSTED Meter ──
        if (countdownTimer <= 0f && !wreckSlowMo && !bustedSlowMo && stealthGraceTimer <= 0f) {
            if (speed > GameConstants.HEAT_SPEED_THRESHOLD_MPH) {
                val excess = ((speed - GameConstants.HEAT_SPEED_THRESHOLD_MPH) / 60f).coerceIn(0f, 1.8f)
                heatScore = (heatScore + rawDt * (0.055f + excess * 0.095f) * diff.copHeatMult).coerceAtMost(3.4f)
            }
            if (isNitro && trafficSnap.any { abs(it.z - playerZ) < 18f }) {
                heatScore = (heatScore + rawDt * 0.085f).coerceAtMost(3.4f)
            }
        }
        heatLevel = when {
            heatScore >= 2.20f -> 3
            heatScore >= 1.15f -> 2
            heatScore >= 0.35f -> 1
            else -> 0
        }
        if (heatLevel > maxHeatReached) maxHeatReached = heatLevel
        if (heatLevel > prevHeatLevel) {
            sfx.playPoliceRadio(heatLevel)
            sirenChirpTimer = 0f
            val sub = when (heatLevel) {
                1 -> "INTERCEPTOR UNIT DISPATCHED"
                2 -> "DUAL CRUISERS FLANKING"
                else -> "ALL UNITS • BOX MANEUVER!"
            }
            pushBanner("HEAT LEVEL $heatLevel", sub, Color(0xFFEF4444), 1.65f)
        }
        prevHeatLevel = heatLevel

        val (anyCopWithinCapture, closestCopDistM) = policePool.stepAll(
            dt = rawDt,
            heatLevel = heatLevel,
            playerX = playerX,
            playerZ = playerZ,
            playerSpeedMph = speed,
            playerNitro = isNitro,
            playerLateralVel = lateralVel,
            onTakedown = { wreckedCop ->
                raceTakedowns++
                totalTakedowns++
                raceCopsHit++
                raceCash += GameConstants.POLICE_TAKEDOWN_BONUS_CASH
                heatScore = (heatScore + 0.45f).coerceAtMost(3.4f)
                if (!s.calmMode) hitStopTimer = 0.045f
                shakeAmp = max(shakeAmp, 0.50f)
                val pan = ((wreckedCop.x - playerX) * 1.4f).coerceIn(-0.9f, 0.9f)
                emitSparks(0.5f + (wreckedCop.x - playerX) * 0.28f, 0.70f, 26, Color(0xFFFF8826))
                sfx.playCollisionImpact(1.0f, isTakedown = true, pan = pan)
                emitPopup("POLICE TAKEDOWN", "+$${GameConstants.POLICE_TAKEDOWN_BONUS_CASH}", Color(0xFF38BDF8))
                pushBanner("POLICE TAKEDOWN!", "+$${GameConstants.POLICE_TAKEDOWN_BONUS_CASH}", Color(0xFF38BDF8), 1.45f)
            },
            onPlayerImpact = { cop, selfDmg, pushDir ->
                val pan = ((cop.x - playerX) * 1.4f).coerceIn(-0.9f, 0.9f)
                lateralVel += pushDir * 0.62f
                speed = (speed * 0.88f).coerceAtLeast(14f)
                heatScore = (heatScore + 0.20f).coerceAtMost(3.4f)
                shakeAmp = max(shakeAmp, 0.36f)
                sfx.playCollisionImpact(0.76f, isTakedown = false, pan = pan)
                if (selfDmg > 0 && invulnTimer <= 0f && !wreckSlowMo && !bustedSlowMo) {
                    hp = (hp - selfDmg).coerceAtLeast(0)
                    invulnTimer = 1.15f
                    damageFlashAlpha = max(damageFlashAlpha, 0.52f)
                    hitSideFlash = if (pan < 0f) -1 else 1
                    if (hp <= 0) {
                        wreckSlowMo = true
                        wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
                        sfx.playWreckedClosure()
                    }
                }
            },
            onEvadedAll = {
                raceCash += GameConstants.POLICE_EVADED_BONUS_CASH
                raceEvadedCops++
                sfx.playPoliceRadio(0)
                emitPopup("PURSUIT EVADED", "+$${GameConstants.POLICE_EVADED_BONUS_CASH}", Color(0xFF4ADE80))
                pushBanner("PURSUIT EVADED!", "+$${GameConstants.POLICE_EVADED_BONUS_CASH} • CLEAR", Color(0xFF4ADE80), 1.50f)
            }
        )
        val policeSnap = policePool.currentList()
        var closestRearCopM = 999f
        for (pi in policeSnap.indices) {
            val pu = policeSnap[pi]
            if (pu.state == PolicePursuitState.WRECKED || pu.state == PolicePursuitState.EVADED) continue
            val pdz = pu.z - playerZ
            if (pdz in -58f..-3.0f && abs(pdz) < closestRearCopM) {
                closestRearCopM = abs(pdz)
            }
        }
        val rearPoliceAlertM = if (closestRearCopM < 900f) closestRearCopM.toInt().coerceAtLeast(1) else 0

        // Cool down Heat slowly when outrunning police at safe cruising pace
        if (heatLevel > 0 && !anyCopWithinCapture && closestCopDistM > 78f && speed <= 80f && !isNitro) {
            heatScore = (heatScore - rawDt * 0.14f).coerceAtLeast(0f)
        }

        // Proximity-scaled siren wail & high-tension BUSTED capture logic
        if (heatLevel > 0 && !wreckSlowMo && !bustedSlowMo) {
            sirenChirpTimer -= rawDt
            if (sirenChirpTimer <= 0f && policeSnap.any { it.state != PolicePursuitState.WRECKED }) {
                sirenChirpTimer = (1.50f - heatLevel * 0.18f).coerceAtLeast(0.90f)
                sfx.playSirenDistanceScaled(closestCopDistM, heatLevel)
            }
            val playerPinned = anyCopWithinCapture && speed < GameConstants.POLICE_BUST_SPEED_THRESHOLD_MPH
            if (playerPinned) {
                bustMeter = (bustMeter + rawDt / GameConstants.POLICE_BUST_FILL_SEC).coerceIn(0f, 1f)
                bustBeepTimer -= rawDt
                if (bustBeepTimer <= 0f) {
                    bustBeepTimer = (0.48f - bustMeter * 0.26f).coerceAtLeast(0.18f)
                    sfx.playBustedWarningBeep(bustMeter)
                }
                if (bustMeter >= 1f) {
                    bustedSlowMo = true
                    bustedSlowMoTimer = GameConstants.BUSTED_SLOWMO_SEC
                    sfx.playBustedClosure()
                }
            } else if (speed > GameConstants.POLICE_ESCAPE_SPEED_MPH || (!anyCopWithinCapture && closestCopDistM > GameConstants.POLICE_BUST_ESCAPE_M)) {
                bustMeter = (bustMeter - rawDt / GameConstants.POLICE_BUST_DRAIN_SEC).coerceAtLeast(0f)
                bustBeepTimer = 0f
            }
        } else if (heatLevel == 0) {
            bustMeter = (bustMeter - rawDt * 1.2f).coerceAtLeast(0f)
            bustBeepTimer = 0f
        }
        copHeat = (heatScore / 3.0f).coerceIn(0f, 1f)
        val curHeatStars = heatLevel

        // Scan 80..320m down the highway for sharp bends, hairpins, S-chicanes & Z-bend switchbacks
        var maxCurve = 0f
        var firstStrongSign = 0
        var reversedStrong = false
        for (look in 6..24) {
            val idx = (segIdx + look) % segCount
            val c = simSegments[idx].curve
            if (abs(c) > abs(maxCurve)) maxCurve = c
            if (abs(c) > 3.2f) {
                val cSign = if (c > 0f) 1 else -1
                if (firstStrongSign == 0) {
                    firstStrongSign = cSign
                } else if (cSign != firstStrongSign) {
                    reversedStrong = true
                }
            }
        }
        val sharpCurveAhead = if (abs(maxCurve) > 2.85f) (maxCurve / 5.2f).coerceIn(-1f, 1f) else 0f
        val upcomingTurnLabel: String? = when {
            reversedStrong && abs(maxCurve) > 4.2f -> if (firstStrongSign > 0) "Z-BEND RIGHT" else "Z-BEND LEFT"
            reversedStrong -> "S-CHICANE"
            abs(maxCurve) > 4.6f -> if (maxCurve > 0f) "HAIRPIN RIGHT" else "HAIRPIN LEFT"
            abs(maxCurve) > 3.0f -> if (maxCurve > 0f) "SHARP RIGHT" else "SHARP LEFT"
            else -> null
        }

        // ── Closed Highway Circuit Lap Gates, Sector Tracking & 3-Lap Victory ──
        val lapLen = GameConstants.LAP_LENGTH_M
        val lapZ = playerZ % lapLen
        val lapRemaining = (lapLen - lapZ).toInt().coerceAtLeast(1)
        val sectorIndex = ((lapZ / (lapLen / GameConstants.SECTORS_PER_LAP)).toInt() + 1).coerceIn(1, GameConstants.SECTORS_PER_LAP)
        val lapFromZ = (playerZ / lapLen).toInt() + 1
        if (lapFromZ > currentLap && !wreckSlowMo && !bustedSlowMo) {
            val rawLapDuration = ((raceTime - lapStartTimeSec) - lapTimeCreditSec).coerceAtLeast(2.0f)
            bestLapSec = if (bestLapSec <= 0f) rawLapDuration else min(bestLapSec, rawLapDuration)
            val completedLapNum = currentLap
            lapStartTimeSec = raceTime
            lapTimeCreditSec = 0f
            currentLap = lapFromZ
            if (!endlessMode && currentLap > totalLaps && !finishFlag) {
                finishFlag = true
                currentLap = totalLaps
                completeRace(
                    raceTime = raceTime,
                    takedowns = raceTakedowns,
                    nearMisses = raceNearMisses,
                    combatCash = raceCash,
                    totalTakedowns = totalTakedowns,
                    topSpeedEver = topSpeedEver
                )
                return
            } else {
                sfx.playLapComplete(completedLapNum)
                val lapSub = if (!endlessMode && currentLap == totalLaps) "FINAL LAP! PUSH HARD" else String.format(java.util.Locale.US, "LAP TIME %.1fs", rawLapDuration)
                pushBanner("LAP $completedLapNum COMPLETE!", lapSub, Color(0xFF4ADE80), 1.65f)
            }
        }
        val liveLapTimeSec = ((raceTime - lapStartTimeSec) - lapTimeCreditSec).coerceAtLeast(0f)

        // Pro Car-Nav GPS spline lookahead (cached per segment index for zero GC churn)
        if (segIdx != lastNavSegIdx || cachedNavCurvePreview.isEmpty()) {
            lastNavSegIdx = segIdx
            val preview = ArrayList<Float>(12)
            var accum = 0f
            for (k in 0..11) {
                accum += simSegments[(segIdx + k) % segCount].curve * 0.20f
                preview.add((accum * 0.24f).coerceIn(-1f, 1f))
            }
            cachedNavCurvePreview = preview
        }
        val isFinalLapFinishApproach = !endlessMode && currentLap == totalLaps && lapRemaining <= 320
        val navInstruction = when {
            rerouteTimer > 0f -> "REROUTING..."
            isFinalLapFinishApproach -> "FINISH ARCH"
            lapRemaining <= 240 -> "LAP $currentLap GATE"
            exitObjective != null && exitDistM <= 420 ->
                if (exitObjective!!.isRightSide) "TAKE BYPASS EXIT" else "TAKE LEFT EXIT"
            else -> "FOLLOW HIGHWAY"
        }
        val navDistanceM = when {
            isFinalLapFinishApproach || lapRemaining <= 240 -> lapRemaining
            exitObjective != null && exitDistM <= 420 -> exitDistM
            else -> lapRemaining
        }

        // Drive live procedural engine & adaptive music
        val engineRpm = rpm
        sfx.updateEngine(
            active = true,
            rpm = engineRpm,
            gear = gear,
            nitro = isNitro,
            inTunnel = effInTunnel,
            chopper = curHeatStars >= 2,
            lowHp = hp < s.playerMaxHp.coerceAtLeast(1) * 0.35f,
            engine = cachedBike.engine,
            speedFrac = (speed / topSpeed.coerceAtLeast(80f)).coerceIn(0f, 1.35f),
            lean = lean,
            tireSlip = tireSlip,
            braking = effectiveBrake && speed > 28f,
            offRoad = offRoad,
            rainAmount = if (curTrack.biome.weather == RashWeather.RAIN) 1f else 0f,
            wetAsphalt = curTrack.biome.wetAsphalt,
            airborne = playerY > 0.08f,
            slowMo = inSlowMo
        )
        val raceProgress = if (endlessMode) (lapZ / lapLen).coerceIn(0f, 1f) else (playerZ / (lapLen * totalLaps)).coerceIn(0f, 1f)
        if (!endlessMode && raceProgress >= 0.75f && !announcedFinalStretch && countdownTimer <= 0f) {
            announcedFinalStretch = true
            sfx.playFinalStretchCue()
        }
        music.intensity = when {
            heatLevel >= 2 -> MusicIntensity.PURSUIT
            !endlessMode && raceProgress >= 0.75f -> MusicIntensity.FINAL_STRETCH
            else -> MusicIntensity.RACE
        }
        music.slowMo = inSlowMo
        music.nitroActive = isNitro

        updateFx(rawDt)
        val sparksSnap = snapshotSparksIfDirty()
        val popupsSnap = snapshotPopupsIfDirty()

        val curHud = _state.value
        val nextState = liveRenderState.copy(
            screen = curHud.screen,
            overlay = curHud.overlay,
            controlConfig = curHud.controlConfig,
            cameraView = curHud.cameraView,
            showMap = curHud.showMap,
            calmMode = curHud.calmMode,
            graphicsQuality = curHud.graphicsQuality,
            difficulty = curHud.difficulty,
            soundEnabled = curHud.soundEnabled,
            engineEnabled = curHud.engineEnabled,
            musicEnabled = curHud.musicEnabled,
            sfxVolume = curHud.sfxVolume,
            engineVolume = curHud.engineVolume,
            musicVolume = curHud.musicVolume,
            hapticsEnabled = curHud.hapticsEnabled,
            hapticIntensity = curHud.hapticIntensity,
            playerX = playerX,
            playerZ = playerZ,
            playerSpeed = speed,
            playerLean = lean,
            leanDeg = lean * 46f,
            playerY = playerY,
            playerVy = playerVy,
            pitch = pitch,
            gear = gear,
            rpm = rpm,
            shiftFlash = shiftFlash,
            tireSlip = tireSlip,
            playerYawDeg = Math.toDegrees(playerYawRad.toDouble()).toFloat(),
            driftAngleDeg = Math.toDegrees(driftSlipRad.toDouble()).toFloat(),
            isDrifting = isDriftingNow,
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
            isGasActive = effectiveGas,
            isBraking = effectiveBrake,
            offRoad = offRoad,
            crashTimer = crashTimer,
            crashSpin = crashSpin,
            attackAnim = attackAnim,
            attackSide = curHud.attackSide,
            attackIsKick = curHud.attackIsKick,
            raceTimeSec = raceTime,
            position = (simRivals.count { !it.isCop && it.z > playerZ } + 1).coerceIn(1, (simRivals.count { !it.isCop } + 1).coerceAtLeast(1)),
            totalRacers = (simRivals.count { !it.isCop } + 1).coerceAtLeast(1),
            raceTakedowns = raceTakedowns,
            raceNearMisses = raceNearMisses,
            raceCashEarned = raceCash,
            totalTakedowns = totalTakedowns,
            topSpeedEver = topSpeedEver,
            copHeat = copHeat,
            bustMeter = bustMeter,
            sirenActive = heatLevel > 0,
            shakeAmp = shakeAmp,
            flashAlpha = flashAlpha,
            flashColor = flashColor,
            hitSideFlash = hitSideFlash,
            impactRollOffset = impactRollOffset,
            impactBlurAmt = impactBlurAmt,
            healFlashAlpha = healFlashAlpha,
            skyOffset = skyOffset,
            comboCount = comboCount,
            comboTimer = comboTimer,
            eventBanner = activeBanner,
            eventBannerSub = activeBannerSub,
            rivals = if (simRivals.isEmpty()) (if (s.rivals.isEmpty()) s.rivals else emptyList()) else simRivals.toList(),
            traffic = trafficSnap,
            hazards = if (simHazards.isEmpty()) (if (s.hazards.isEmpty()) s.hazards else emptyList()) else simHazards.toList(),
            nitroPickups = if (pickupsDirty) {
                pickupsDirty = false
                (if (simPickups.isEmpty()) emptyList() else simPickups.toList()).also { cachedPickupsSnap = it }
            } else cachedPickupsSnap,
            bulletTracers = if (simTracers.isEmpty()) (if (s.bulletTracers.isEmpty()) s.bulletTracers else emptyList()) else simTracers.toList(),
            sparks = sparksSnap ?: s.sparks,
            popups = popupsSnap ?: s.popups,
            closestLeftRival = simRivals.firstOrNull { !it.wrecked && it.x < playerX && abs(it.z - playerZ) <= 22f && abs(it.x - playerX) <= 0.95f },
            closestRightRival = simRivals.firstOrNull { !it.wrecked && it.x >= playerX && abs(it.z - playerZ) <= 22f && abs(it.x - playerX) <= 0.95f },
            bossHp = simRivals.firstOrNull { it.isBoss }?.let { (it.hp.toFloat() / it.maxHp.coerceAtLeast(1) * 100f) } ?: curHud.bossHp,
            activeCoincidence = activeCoincidence,
            oddsMultiplier = oddsMultiplier,
            gunfireAlertTimer = gunfireAlertTimer,
            muzzleFlashAlpha = muzzleFlashAlpha,
            muzzleFlashX = muzzleFlashX,
            muzzleFlashY = muzzleFlashY,
            countdownTimer = countdownTimer,
            threatLeft = 0f,
            threatRight = 0f,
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
            chopperSearchX = 0f,
            radioCallout = radioCallout,
            gapToNextM = 0,
            pbDeltaSec = null,
            activeBranch = activeBranch,
            activeForkIndex = activeForkIndex,
            upcomingFork = upcomingFork,
            aimedBranch = aimedBranch,
            shortcutsTaken = shortcutsTaken,
            signalTrap = SignalTrapTelemetry(
                activeSignal = activeSignal,
                signalBlinkOn = signalBlinkOn,
                exitObjective = exitObjective,
                exitDistanceM = exitDistM,
                activeBlockerCount = activeBlockersNow,
                baitedCount = baitedCount,
                exitsCleared = exitsCleared,
                exitsMissed = exitsMissed,
                reactionPip = reactionPip,
                exitStamp = exitStamp,
                lastSideCue = lastSignalSideCue
            ),
            currentLap = currentLap,
            totalLaps = totalLaps,
            endlessMode = endlessMode,
            lapTimeSec = liveLapTimeSec,
            bestLapSec = bestLapSec,
            sectorIndex = sectorIndex,
            totalDistanceM = playerZ,
            navCurvePreview = cachedNavCurvePreview,
            navInstruction = navInstruction,
            navDistanceM = navDistanceM,
            isRerouting = rerouteTimer > 0f,
            rerouteTimer = rerouteTimer,
            damageFlashAlpha = damageFlashAlpha,
            wreckSlowMo = wreckSlowMo,
            bustedSlowMo = bustedSlowMo,
            heatLevel = heatLevel,
            maxHeatReached = maxHeatReached,
            policeUnits = policeSnap,
            bestSpeedThisRaceMph = raceTopSpeedMph.coerceAtLeast(speed.toInt()),
            stealthGraceSec = stealthGraceTimer,
            draftingHeavyTruck = draftingHeavyTruck,
            draftCharge = draftCharge,
            rearPoliceAlertM = rearPoliceAlertM,
            upcomingTurnLabel = upcomingTurnLabel,
            oilSlipTimer = oilSlipTimer
        )
        // Always update 60 Hz OpenGL render state immediately
        liveRenderState = nextState

        // Throttle Compose HUD StateFlow emissions to ~20 Hz (50ms) unless an immediate cue occurred
        val nowNs = System.nanoTime()
        val totalExitsNow = exitsCleared + exitsMissed
        val criticalChange = activeSignal != prevHudSignal ||
            activeBlockersNow != prevHudBlockers ||
            totalExitsNow != prevHudExitsCount ||
            heatLevel != s.heatLevel ||
            wreckSlowMo != s.wreckSlowMo ||
            bustedSlowMo != s.bustedSlowMo ||
            sparksSnap != null ||
            popupsSnap != null ||
            (countdownTimer <= 0f && s.countdownTimer > 0f) ||
            shakeAmp > s.shakeAmp + 0.08f ||
            lastHudEmitNs == 0L
        if (criticalChange || (nowNs - lastHudEmitNs) >= GameConstants.HUD_EMIT_INTERVAL_NS) {
            lastHudEmitNs = nowNs
            prevHudSignal = activeSignal
            prevHudBlockers = activeBlockersNow
            prevHudExitsCount = totalExitsNow
            _state.update { cur ->
                if (cur.screen != RashScreen.RACE || cur.overlay != RashOverlay.None) {
                    cur
                } else {
                    nextState.copy(
                        screen = cur.screen,
                        overlay = cur.overlay,
                        controlConfig = cur.controlConfig,
                        cameraView = cur.cameraView,
                        showMap = cur.showMap,
                        calmMode = cur.calmMode,
                        graphicsQuality = cur.graphicsQuality,
                        difficulty = cur.difficulty,
                        soundEnabled = cur.soundEnabled,
                        engineEnabled = cur.engineEnabled,
                        musicEnabled = cur.musicEnabled,
                        sfxVolume = cur.sfxVolume,
                        engineVolume = cur.engineVolume,
                        musicVolume = cur.musicVolume,
                        hapticsEnabled = cur.hapticsEnabled,
                        hapticIntensity = cur.hapticIntensity,
                        tokens = cur.tokens,
                        roadPassXp = cur.roadPassXp,
                        roadPassVipUnlocked = cur.roadPassVipUnlocked,
                        claimedFreePassTiers = cur.claimedFreePassTiers,
                        claimedVipPassTiers = cur.claimedVipPassTiers,
                        vipActive = cur.vipActive,
                        starterPackPurchased = cur.starterPackPurchased,
                        selectedPaintId = cur.selectedPaintId,
                        ownedPaintIds = cur.ownedPaintIds,
                        selectedUnderglowId = cur.selectedUnderglowId,
                        ownedUnderglowIds = cur.ownedUnderglowIds,
                        selectedNitroFlameId = cur.selectedNitroFlameId,
                        ownedNitroFlameIds = cur.ownedNitroFlameIds,
                        vanityPlateText = cur.vanityPlateText,
                        vipDailyReviveDay = cur.vipDailyReviveDay,
                        dailyFeaturedCompletedDay = cur.dailyFeaturedCompletedDay,
                        isDailyFeaturedRace = cur.isDailyFeaturedRace,
                        ftueStep = cur.ftueStep,
                        tutorialCompleted = cur.tutorialCompleted
                    )
                }
            }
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
        RashTrackSpawner.tryCreatePickup(
            zPos = zPos,
            trackLength = curTrack.lengthMeters,
            forks = simForks,
            activeBranch = activeBranch,
            existingPickups = simPickups,
            diff = diff,
            kind = PickupKind.NITRO,
            id = nextPickupId++
        )?.let {
            simPickups.add(it)
            pickupsDirty = true
        }
    }

    private fun spawnHealthPickup(zPos: Float, diff: RashDifficulty) {
        RashTrackSpawner.tryCreatePickup(
            zPos = zPos,
            trackLength = curTrack.lengthMeters,
            forks = simForks,
            activeBranch = activeBranch,
            existingPickups = simPickups,
            diff = diff,
            kind = PickupKind.HEALTH,
            id = nextPickupId++
        )?.let {
            simPickups.add(it)
            pickupsDirty = true
        }
    }

    private fun rollCoincidenceEvent(diff: RashDifficulty): CoincidenceEvent =
        RashTrackSpawner.rollCoincidenceEvent(id = nextFxId++, diff = diff)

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

    private fun spawnTraffic(playerZ: Float, diff: RashDifficulty = _state.value.difficulty): Boolean {
        val car = RashTrackSpawner.tryCreateTrafficCar(
            playerZ = playerZ,
            track = curTrack,
            forks = simForks,
            activeBranch = activeBranch,
            existingTraffic = simTraffic,
            existingHazards = simHazards,
            diff = diff,
            oncomingStreak = trafficOncomingStreak,
            sameWayStreak = trafficSameWayStreak,
            id = nextTrafficId++
        ) ?: return false
        if (car.oncoming) {
            trafficOncomingStreak++
            trafficSameWayStreak = 0
        } else {
            trafficSameWayStreak++
            trafficOncomingStreak = 0
        }
        simTraffic.add(car)
        return true
    }

    private fun advanceRaceContracts(
        existing: List<MissionContract>,
        today: Long,
        savedDay: Long,
        baits: Int,
        cleanMerges: Int,
        nearMisses: Int,
        takedowns: Int,
        isTop2: Boolean,
        evadedCops: Int
    ): List<MissionContract> {
        val base = if (savedDay == today && existing.size == 3) existing else RashMonetizationCatalog.dailyContractsForDay(today)
        return base.map { c ->
            val delta = when (c.kind) {
                ContractKind.BAIT_TRAP -> baits
                ContractKind.CLEAN_MERGE -> cleanMerges
                ContractKind.NEAR_MISS -> nearMisses
                ContractKind.TAKEDOWNS -> takedowns
                ContractKind.RACE_WINS -> if (isTop2) 1 else 0
                ContractKind.POLICE_EVADE -> evadedCops
            }
            if (delta <= 0 || c.isComplete) c
            else c.copy(progress = (c.progress + delta).coerceAtMost(c.kind.target))
        }
    }

    private fun completeRace(
        raceTime: Float,
        takedowns: Int,
        nearMisses: Int,
        combatCash: Int,
        totalTakedowns: Int,
        topSpeedEver: Int
    ) {
        val finishZ = liveRenderState.playerZ
        val racersAhead = simRivals.count { !it.isCop && it.z > finishZ }
        val liveTotal = (simRivals.count { !it.isCop } + 1).coerceAtLeast(1)
        val place = (racersAhead + 1).coerceIn(1, liveTotal)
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

        val curS = _state.value
        val today = todayEpochDay()
        val prize = (basePrize * op.cashMult * curS.difficulty.payoutMult).toInt() + streakBonus + bossBonus
        val vipCashBonus = if (curS.vipActive) (prize * 0.35f).toInt() else 0
        val featuredSpec = RashMonetizationCatalog.dailyFeaturedForDay(today, RashCatalog.tracks)
        val scoredDailyBounty = curS.isDailyFeaturedRace && place <= 3 && curS.dailyFeaturedCompletedDay != today
        val dailyBonusCash = if (scoredDailyBounty) featuredSpec.bonusCash else 0
        val dailyBonusTokens = if (scoredDailyBounty) featuredSpec.bonusTokens else 0

        val starsEarned = RashMonetizationCatalog.computeTrackStars(place, crashCount = raceCrashesCount, cleanMerges = exitsCleared)
        val prevStars = curS.trackRecords[curTrack.index]?.stars ?: 0
        val starTokens = if (starsEarned > prevStars) (starsEarned - prevStars) * 2 else 0
        val bossTokens = if (bossDefeated) 10 else 0
        val tokensEarned = starTokens + bossTokens + dailyBonusTokens

        val rawPassXp = 55 + (if (place == 1) 45 else if (place <= 3) 25 else 10) + nearMisses * 2 + takedowns * 8 + baitedCount * 6
        val passMult = (if (curS.roadPassVipUnlocked) 1.25f else 1.0f) * (if (curS.isDailyFeaturedRace) 2.0f else 1.0f)
        val passXpEarned = (rawPassXp * passMult).toInt()
        val rankedDelta = when (place) {
            1 -> 35
            2 -> 18
            3 -> 8
            else -> -10
        }
        val nextRankedRating = (curS.rankedRating + rankedDelta).coerceAtLeast(0)

        val totalEarned = prize + combatCash + vipCashBonus + dailyBonusCash
        val newCash = curS.cash + totalEarned
        val newTokens = curS.tokens + tokensEarned
        val beatExistingBestTime = prefsRepo.saveRaceResult(curTrack.index, place, raceTime, nextStreak, starsEarned)
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playVictoryClosure(place = place, isBossDefeated = bossDefeated, isNewBest = beatExistingBestTime)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false

        val updatedRecords = loadTrackRecords()
        val updatedTotalStars = updatedRecords.values.sumOf { it.stars }
        val updatedContracts = advanceRaceContracts(
            existing = curS.activeContracts,
            today = today,
            savedDay = curS.contractEpochDay,
            baits = baitedCount,
            cleanMerges = exitsCleared,
            nearMisses = nearMisses,
            takedowns = takedowns,
            isTop2 = place in 1..2,
            evadedCops = raceEvadedCops
        )
        val prevProfile = curS.riderProfile
        val nextWins = prevProfile.totalWins + if (place == 1) 1 else 0
        val nextProfile = prevProfile.copy(
            totalRaces = prevProfile.totalRaces + 1,
            totalWins = nextWins,
            totalPodiums = prevProfile.totalPodiums + if (place in 1..3) 1 else 0,
            totalHitsLanded = prevProfile.totalHitsLanded + raceHitsLanded,
            totalNearMisses = prevProfile.totalNearMisses + nearMisses,
            totalShortcuts = prevProfile.totalShortcuts + shortcutsTaken,
            totalCashEarnedCareer = prevProfile.totalCashEarnedCareer + totalEarned,
            totalCrownsEarnedCareer = prevProfile.totalCrownsEarnedCareer + tokensEarned
        )
        persistRiderProfile(nextProfile)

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
            copsHit = raceCopsHit
        )

        _state.update {
            it.copy(
                eventBanner = null,
                eventBannerSub = null,
                cash = newCash,
                tokens = newTokens,
                roadPassXp = it.roadPassXp + passXpEarned,
                rankedRating = nextRankedRating,
                totalTrackStars = updatedTotalStars,
                activeContracts = updatedContracts,
                contractEpochDay = today,
                dailyFeaturedCompletedDay = if (scoredDailyBounty) today else it.dailyFeaturedCompletedDay,
                isDailyFeaturedRace = false,
                tutorialCompleted = true,
                ftueStep = 3,
                totalTakedowns = totalTakedowns,
                topSpeedEver = topSpeedEver,
                winStreak = nextStreak,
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
                    prizeCash = prize,
                    combatCash = combatCash,
                    totalCashEarned = totalEarned,
                    hasNextTrack = curTrack.index < RashCatalog.tracks.lastIndex && place <= 3,
                    newBestTime = beatExistingBestTime,
                    bossDefeated = bossDefeated,
                    stats = breakdown,
                    lapsCompleted = totalLaps,
                    bestLapSec = bestLapSec,
                    totalDistanceM = liveRenderState.totalDistanceM,
                    heatReached = maxHeatReached,
                    isEndlessEligible = true,
                    starsEarned = starsEarned,
                    tokensEarned = tokensEarned,
                    passXpEarned = passXpEarned,
                    rankedDelta = rankedDelta,
                    vipCashBonus = vipCashBonus,
                    isDailyEvent = curS.isDailyFeaturedRace,
                    doubleCashClaimed = false
                )
            )
        }
        persistEconomy()
        persistLiveOps()
    }

    private fun finishFail(reason: String, combatCash: Int) {
        val curS = _state.value
        val liveS = liveRenderState
        val today = todayEpochDay()
        val prevProfile = curS.riderProfile
        val isBusted = reason == "BUSTED"
        val kept = combatCash / 2
        val newCash = (curS.cash + kept).coerceAtLeast(0)
        val passXpPartial = (25 + liveS.raceNearMisses + liveS.raceTakedowns * 5).coerceAtMost(90)
        val updatedContracts = advanceRaceContracts(
            existing = curS.activeContracts,
            today = today,
            savedDay = curS.contractEpochDay,
            baits = baitedCount,
            cleanMerges = exitsCleared,
            nearMisses = liveS.raceNearMisses,
            takedowns = liveS.raceTakedowns,
            isTop2 = false,
            evadedCops = raceEvadedCops
        )

        val nextProfile = prevProfile.copy(
            totalRaces = prevProfile.totalRaces + 1,
            totalWrecks = prevProfile.totalWrecks + if (!isBusted) 1 else 0,
            totalArrests = prevProfile.totalArrests + if (isBusted) 1 else 0,
            totalHitsLanded = prevProfile.totalHitsLanded + raceHitsLanded,
            totalNearMisses = prevProfile.totalNearMisses + liveS.raceNearMisses,
            totalShortcuts = prevProfile.totalShortcuts + shortcutsTaken,
            totalCashEarnedCareer = prevProfile.totalCashEarnedCareer + kept
        )
        persistRiderProfile(nextProfile)

        val breakdown = RaceStatsBreakdown(
            place = 0,
            totalRacers = curTrack.rivalCount + 1,
            durationSec = liveS.raceTimeSec,
            topSpeedMph = raceTopSpeedMph.coerceAtLeast(liveS.playerSpeed.toInt()),
            hitsLanded = raceHitsLanded,
            takedowns = liveS.raceTakedowns,
            nearMisses = liveS.raceNearMisses,
            shortcutsTaken = shortcutsTaken,
            speedTrapsHit = speedTrapsHit,
            copsHit = raceCopsHit
        )

        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        if (isBusted && !bustedSlowMo) sfx.playBustedClosure() else if (!isBusted && !wreckSlowMo) sfx.playWreckedClosure()
        wreckSlowMo = false
        bustedSlowMo = false
        val canFreeVipContinue = curS.vipActive && curS.vipDailyReviveDay != today
        _state.update {
            it.copy(
                eventBanner = null,
                eventBannerSub = null,
                cash = newCash,
                roadPassXp = it.roadPassXp + passXpPartial,
                activeContracts = updatedContracts,
                contractEpochDay = today,
                riderProfile = nextProfile,
                wreckSlowMo = false,
                bustedSlowMo = false,
                overlay = RashOverlay.RaceFail(
                    trackName = curTrack.name,
                    reason = reason,
                    progressPct = (liveS.progress * 100f).toInt().coerceIn(0, 99),
                    takedowns = liveS.raceTakedowns,
                    cashKept = kept,
                    stats = breakdown,
                    lapsCompleted = (currentLap - 1).coerceAtLeast(0),
                    totalLaps = totalLaps,
                    totalDistanceM = liveS.totalDistanceM,
                    bestSpeedMph = raceTopSpeedMph.coerceAtLeast(liveS.playerSpeed.toInt()),
                    heatReached = maxHeatReached,
                    continueCostTokens = RashMonetizationCatalog.REPAIR_CONTINUE_TOKENS,
                    canContinueFreeVip = canFreeVipContinue,
                    continuesUsedThisRace = curS.continuesUsedThisRace
                )
            )
        }
        persistEconomy()
        persistLiveOps()
    }

    // --- Player Controls ---

    internal fun applySteerResponseCurve(raw: Float, deadzone: Float, sensitivity: Float): Float =
        RashControlPresets.applySteerResponseCurve(raw, deadzone, sensitivity)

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

    fun setGas(active: Boolean) {
        gasHeld = active
    }

    fun setBrake(active: Boolean) {
        brakeHeld = active
    }

    fun triggerHornAndRam() {
        val s = _state.value
        if (s.screen != RashScreen.RACE || s.overlay != RashOverlay.None) return
        sfx.playHornAlert()
        // If a rival is within melee strike reach, hit the rival via performAttack; otherwise side-shove adjacent traffic blockers!
        val weapon = s.equippedWeapon
        val reach = weapon.reach + 0.14f
        val hasRivalInReach = simRivals.any { r ->
            !r.wrecked &&
                (r.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || r.branch == activeBranch) &&
                (r.z - s.playerZ) in -10f..26f &&
                abs(r.x - s.playerX) <= reach + 0.18f
        }
        if (hasRivalInReach) {
            performAttack(isKick = false)
            return
        }
        var hitCarIdx = -1
        var bestCarDist = Float.MAX_VALUE
        for (i in simTraffic.indices) {
            val c = simTraffic[i]
            if (c.oncoming) continue
            val dz = c.z - s.playerZ
            val dx = abs(c.x - s.playerX)
            if (dz in -7f..14f && dx <= reach + 0.36f) {
                val d = dx + abs(dz) * 0.05f
                if (d < bestCarDist) {
                    bestCarDist = d
                    hitCarIdx = i
                }
            }
        }
        if (hitCarIdx >= 0) {
            val activeBike = RashCatalog.bikeById(s.playerBikeId)
            val c = simTraffic[hitCarIdx]
            val pushDir = if (c.x >= s.playerX) 1f else -1f
            val pushAmt = 0.24f * weapon.knockback.coerceAtLeast(0.8f) * activeBike.ramPower
            val nextCarX = (c.x + pushDir * pushAmt).coerceIn(-0.92f, 0.92f)
            simTraffic[hitCarIdx] = c.copy(
                x = nextCarX,
                speed = (c.speed * 0.88f).coerceAtLeast(18f),
                aiState = PettyAiState.CRUISING
            )
            sfx.playRashPunch(pan = (pushDir * 0.65f).coerceIn(-0.8f, 0.8f))
            emitSparks(0.5f + (c.x - s.playerX) * 0.34f, 0.66f, 10, weapon.accent)
            emitPopup("+$35", "SHOVE", weapon.accent)
            raceHitsLanded++
            _state.update {
                it.copy(
                    attackAnim = 1f,
                    attackSide = if (pushDir > 0f) 1 else -1,
                    attackIsKick = false,
                    raceCashEarned = it.raceCashEarned + 35,
                    shakeAmp = 0.20f,
                    traffic = simTraffic.toList(),
                    sparks = simSparks.toList(),
                    popups = simPopups.toList()
                )
            }
            liveRenderState = _state.value
        } else {
            performAttack(isKick = false)
        }
    }

    fun performKick() = performAttack(isKick = true)
    fun performStrike() = performAttack(isKick = false)

    private fun performAttack(isKick: Boolean) {
        val s = _state.value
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

        val activeBike = RashCatalog.bikeById(s.playerBikeId)
        val massStability = (230f / activeBike.massKg.coerceIn(18f, 2600f)).coerceIn(0.36f, 1.42f)

        if (targetIdx >= 0) {
            val r = simRivals[targetIdx]
            val op = RashCatalog.operatorById(s.selectedOperatorId)
            val targetWeight = if (r.isCop || r.isBoss) 1.32f else 1.0f
            val dmg = ((if (isKick) 22 else weapon.damage) * op.meleeMult * (0.85f + activeBike.ramPower * 0.18f)).toInt()
            val knock = (if (isKick) 1.75f else weapon.knockback * 1.42f) * activeBike.ramPower
            val newHp = (r.hp - dmg).coerceAtLeast(0)
            val newVx = r.vx + side * knock
            // Realistic Newton's 3rd-law directional counter-impulse, lean kick, camera roll jolt & speed cost
            val weaponRecoil = when {
                isKick -> 0.88f
                weapon == RashWeapon.PIPE -> 0.62f
                weapon == RashWeapon.CHAIN -> 0.44f
                else -> 0.38f
            }
            val recoilImpulse = weaponRecoil * massStability * targetWeight
            lateralVel -= side * recoilImpulse
            leanVel -= side * (if (isKick) 1.38f else 0.90f) * massStability
            impactRollVel -= side * (if (isKick) 14.5f else 9.5f) * massStability
            impactBlurAmt = max(impactBlurAmt, if (isKick) 0.24f else 0.16f)
            wobbleAmp = max(wobbleAmp, if (isKick) 0.20f else 0.12f)
            val speedLossFrac = if (isKick) 0.965f else 0.980f
            val postAttackSpeed = (s.playerSpeed * speedLossFrac).coerceAtLeast(0f)
            val (recoilMinX, recoilMaxX) = GameConstants.computePlayerLateralBounds(exitObjective, s.playerZ)
            val shiftedPlayerX = (s.playerX - side * (if (isKick) 0.045f else 0.024f) * massStability).coerceIn(recoilMinX, recoilMaxX)
            val copAlert = if (r.isCop) 1.0f else min(1f, s.copHeat + curTrack.copAggressive * 0.38f)
            raceHitsLanded++
            if (r.isCop) {
                raceCopsHit++
            }

            val strikePan = ((r.x - s.playerX) * 1.4f).coerceIn(-0.90f, 0.90f)
            when {
                isKick -> sfx.playRashKick(pan = strikePan)
                weapon == RashWeapon.CHAIN -> sfx.playRashChainClang(pan = strikePan)
                weapon == RashWeapon.PIPE -> sfx.playRashPipeSmash(pan = strikePan)
                else -> sfx.playRashPunch(pan = strikePan)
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
                impactBlurAmt = max(impactBlurAmt, 0.36f)
                impactFlashAlpha = max(impactFlashAlpha, 0.16f)
                impactFlashColor = weapon.accent
                sfx.playRashTakedown(pan = strikePan)
                val verb = if (isKick) "KO" else weapon.displayName
                val entry = "${r.name} • $verb"
                pushBanner(
                    if (nextCombo >= 2) "${nextCombo}× KO" else "KO!",
                    "+$$totalBounty",
                    if (r.isBoss) Color(0xFFFFD166) else Color(0xFFFFB74D),
                    1.15f
                )
                _state.update {
                    it.copy(
                        playerX = shiftedPlayerX,
                        playerSpeed = postAttackSpeed,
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
                        impactRollOffset = impactRollOffset,
                        impactBlurAmt = impactBlurAmt,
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
                emitPopup("-$dmg", if (isKick) "BOOT" else "HIT", weapon.accent)
                _state.update {
                    it.copy(
                        playerX = shiftedPlayerX,
                        playerSpeed = postAttackSpeed,
                        attackAnim = 1f,
                        attackSide = side,
                        attackIsKick = isKick,
                        copHeat = copAlert,
                        shakeAmp = if (isKick) 0.24f else 0.16f,
                        impactRollOffset = impactRollOffset,
                        impactBlurAmt = impactBlurAmt,
                        rivals = simRivals.toList(),
                        sparks = simSparks.toList(),
                        popups = simPopups.toList()
                    )
                }
            }
        } else {
            // Realistic body-shift & balance torque even when swinging/kicking into open air
            lateralVel -= side * (if (isKick) 0.34f else 0.16f) * massStability
            leanVel -= side * (if (isKick) 0.65f else 0.32f) * massStability
            impactRollVel -= side * (if (isKick) 6.5f else 3.2f) * massStability
            val whiffSpeed = (s.playerSpeed * (if (isKick) 0.985f else 0.993f)).coerceAtLeast(0f)
            if (isKick) sfx.playDetentTick() else sfx.playHoldSwap()
            _state.update {
                it.copy(
                    playerSpeed = whiffSpeed,
                    attackAnim = 1f,
                    attackSide = side,
                    attackIsKick = isKick,
                    impactRollOffset = impactRollOffset
                )
            }
        }
        // Keep the 60 Hz render snapshot and next stepFrame() in sync with attackSide/attackAnim/attackIsKick.
        liveRenderState = _state.value
    }

    // --- Navigation & Garage Actions ---

    fun startDailyFeaturedRace() {
        val today = todayEpochDay()
        val featured = RashMonetizationCatalog.dailyFeaturedForDay(today, RashCatalog.tracks)
        startRaceInternal(featured.trackIndex, isDailyFeatured = true)
    }

    fun startRace(trackIndex: Int = _state.value.selectedTrackIndex) {
        startRaceInternal(trackIndex, isDailyFeatured = false)
    }

    private fun startRaceInternal(trackIndex: Int, isDailyFeatured: Boolean) {
        val safeIdx = trackIndex.coerceIn(0, RashCatalog.tracks.lastIndex)
        val targetTrack = RashCatalog.tracks[safeIdx]
        val curS = _state.value
        raceCrashesCount = 0
        raceEvadedCops = 0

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
        val diff = curS.difficulty
        simRivals.clear()
        trafficPool.resetForRace(curTrack, diff)
        simTraffic = trafficPool.currentList().toMutableList()
        sirenChirpTimer = 0f
        trafficSpawnAccum = 0f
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
        gasHeld = false
        brakeHeld = false
        leanVel = 0f
        lateralVel = 0f
        playerYawRad = 0f
        playerYawRate = 0f
        driftSlipRad = 0f
        isDriftingNow = false
        prevRoadSlope = 0f
        suspOffset = 0f
        suspVel = 0f
        wobbleAmp = 0f
        hitSideFlash = 0
        impactFlashAlpha = 0f
        impactRollOffset = 0f
        impactRollVel = 0f
        impactBlurAmt = 0f
        healFlashAlpha = 0f
        healthPickupAccum = 0f
        prevDrafting = false
        prevDraftingHeavyTruck = false
        draftCharge = 0f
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
        announcedFinalStretch = false
        tireScreechCooldown = 0f
        lastHudEmitNs = 0L

        val bike = RashCatalog.bikeById(_state.value.playerBikeId)
        val op = RashCatalog.operatorById(_state.value.selectedOperatorId)
        cachedBike = bike
        cachedOp = op
        val maxHp = (bike.baseArmor + _state.value.armorLevel * 22).coerceAtLeast(100)

        val isBossRace = !isDailyFeatured && RashCatalog.isBossTrack(safeIdx)
        val bossName: String? = if (isBossRace) RashCatalog.bossNameFor(curTrack.worldRegion) else null
        val prevBestTime = prefsRepo.getBestTime(safeIdx)
        oilSlipTimer = 0f
        // Spawn independent racing rivals on a clean staggered grid ahead (each runs its own natural pace!)
        val tier = curTrack.difficultyTier.coerceIn(1, 5)
        val rivalPalette = TrafficAI.STYLIZED_CAR_PALETTE
        val gridLanes = if (curTrack.isLeftHandTraffic) {
            floatArrayOf(-0.65f, -0.22f)
        } else {
            floatArrayOf(0.22f, 0.65f)
        }
        val rivalCount = curTrack.rivalCount.coerceIn(3, 7)
        simRivals = MutableList(rivalCount) { i ->
            val laneX = gridLanes[i % gridLanes.size]
            val startZ = 20f + i * 16f
            val isThisBoss = isBossRace && i == rivalCount - 1
            val baseSpd = (78f + tier * 5.2f + i * 4.8f) * diff.aiSpeedMult.coerceIn(0.86f, 1.16f) * (if (isThisBoss) 1.07f else 1f)
            val rivalHp = if (isThisBoss) 180 + tier * 24 else (78 + tier * 12).coerceAtLeast(60)
            RivalRider(
                id = 500 + i,
                name = if (isThisBoss && bossName != null) bossName else RashCatalog.rivalNames[i % RashCatalog.rivalNames.size],
                bikeColor = if (isThisBoss) Color(0xFFFF384D) else rivalPalette[(i + 1) % rivalPalette.size],
                jacketColor = if (isThisBoss) Color(0xFFFFD54F) else Color(0xFFE8E6DE),
                x = laneX,
                z = startZ,
                speed = 0f,
                baseSpeed = baseSpd,
                hp = rivalHp,
                maxHp = rivalHp,
                isBoss = isThisBoss,
                isCop = false
            )
        }
        simHazards = RashTrackSpawner.buildTrackHazards(curTrack, simForks)
        simPickups = mutableListOf()

        // Reset Pass A & B loop, police, damage, nav & Nitro canister pool
        policePool.resetForRace()
        currentLap = 1
        totalLaps = GameConstants.DEFAULT_TOTAL_LAPS
        endlessMode = false
        lapStartTimeSec = 0f
        bestLapSec = 0f
        lapTimeCreditSec = 0f
        bypassSurgeTimer = 0f
        rerouteTimer = 0f
        damageFlashAlpha = 0f
        wreckSlowMo = false
        wreckSlowMoTimer = 0f
        bustedSlowMo = false
        bustedSlowMoTimer = 0f
        heatScore = 0f
        heatLevel = 0
        maxHeatReached = 0
        prevHeatLevel = 0
        bustBeepTimer = 0f
        scrapeDmgAccum = 0f
        lastNavSegIdx = -1
        cachedNavCurvePreview = emptyList()
        stealthGraceTimer = 0f

        // Pre-populate 6 pooled 3D powerups: Cyan Nitro, Emerald Health Pills, and Gold/Indigo Lose-Police Pills
        val lanes = GameConstants.LANE_CENTERS_NORM
        val pickupZs = floatArrayOf(85f, 185f, 290f, 405f, 520f, 640f)
        val initialKinds = arrayOf(
            PickupKind.NITRO,
            PickupKind.HEALTH,
            PickupKind.NITRO,
            PickupKind.LOSE_POLICE,
            PickupKind.NITRO,
            PickupKind.HEALTH
        )
        for (pIdx in 0 until GameConstants.NITRO_PICKUP_CAPACITY) {
            simPickups.add(
                NitroPickup(
                    id = nextPickupId++,
                    x = lanes[(pIdx * 2 + 1) % lanes.size],
                    z = pickupZs[pIdx],
                    branch = RouteBranch.MAIN,
                    fuelValue = GameConstants.NITRO_PICKUP_REFILL,
                    healFraction = GameConstants.HEALTH_PICKUP_FRACTION,
                    collected = false,
                    kind = initialKinds[pIdx % initialKinds.size]
                )
            )
        }
        cachedPickupsSnap = simPickups.toList()
        pickupsDirty = false

        // Initialize Signal Trap mode state so the 250m advance gantry sits right ahead on frame 1!
        activeSignal = SignalDirection.NONE
        signalJustCancelled = false
        signalBlinkTimer = 0f
        signalBlinkOn = false
        exitSequenceIdx = 0
        postExitMergeTimer = 0f
        postExitMergeSide = 1
        reactionPip = null
        exitStamp = null
        baitedCount = 0
        exitsCleared = 0
        exitsMissed = 0
        lastBaitTimeSec = -10f
        lastCrashTimeSec = -10f
        lastSignalSideCue = null
        prevHudSignal = SignalDirection.NONE
        prevHudBlockers = 0
        prevHudExitsCount = 0
        val firstExitConfig = signalTrapConfig.copy(
            exitIntervalMinM = 285f,
            exitIntervalMaxM = 315f
        )
        exitObjective = SignalTrapAiEngine.buildNextExit(
            currentZ = 0f,
            trackLength = curTrack.lengthMeters,
            isLeftHandTraffic = curTrack.isLeftHandTraffic,
            sequenceIdx = 0,
            config = firstExitConfig
        )

        sfx.playRaceLaunch()
        val raceStartState = _state.value.copy(
                screen = RashScreen.RACE,
                selectedTrackIndex = safeIdx,
                trackName = curTrack.name,
                trackLength = GameConstants.LAP_LENGTH_M * GameConstants.DEFAULT_TOTAL_LAPS,
                segments = simSegments,
                forks = simForks,
                activeBranch = RouteBranch.MAIN,
                activeForkIndex = -1,
                upcomingFork = null,
                aimedBranch = if (curTrack.isLeftHandTraffic) RouteBranch.LEFT else RouteBranch.RIGHT,
                shortcutsTaken = 0,
                playerX = if (curTrack.isLeftHandTraffic) -0.22f else 0.22f,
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
                playerYawDeg = 0f,
                driftAngleDeg = 0f,
                isDrifting = false,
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
                nitroFuel = 0.65f,
                driftCharge = 0f,
                isNitroActive = false,
                isGasActive = false,
                isBraking = false,
                offRoad = false,
                crashTimer = 0f,
                crashSpin = 0f,
                attackAnim = 0f,
                raceTimeSec = 0f,
                position = (simRivals.count { !it.isCop } + 1).coerceAtLeast(1),
                totalRacers = (simRivals.count { !it.isCop } + 1).coerceAtLeast(1),
                raceTakedowns = 0,
                raceNearMisses = 0,
                raceCashEarned = 0,
                copHeat = 0f,
                bustMeter = 0f,
                sirenActive = false,
                shakeAmp = 0f,
                flashAlpha = 0f,
                skyOffset = 0f,
                comboCount = 0,
                comboTimer = 0f,
                eventBanner = if (isBossRace) "BOSS DUEL // ${bossName ?: "RIVAL"}" else if (isDailyFeatured) "DAILY BOUNTY" else "GET READY",
                eventBannerSub = "${curTrack.name} • ${if (curTrack.isLeftHandTraffic) "LHT" else "RHT"} • 3-LAP CIRCUIT",
                eventBannerColor = if (isBossRace) Color(0xFFFFD54F) else curTrack.accent,
                pbTimeSec = prevBestTime,
                pbDeltaSec = null,
                isBossRace = isBossRace,
                bossName = bossName,
                bossHp = 100f,
                isDailyFeaturedRace = isDailyFeatured,
                continuesUsedThisRace = 0,
                ftueStep = if (curS.tutorialCompleted) 3 else 0,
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
                heatStars = 0,
                speedTrapsHit = 0,
                slowMoTimer = 0f,
                invulnTimer = 0f,
                steerButtonDir = 0f,
                killFeed = emptyList(),
                nowPlayingTrack = trackMusic.title,
                nowPlayingGenre = trackMusic.genre.name.replace('_', ' '),
                signalTrap = SignalTrapTelemetry(
                    exitObjective = exitObjective,
                    exitDistanceM = exitObjective?.exitZ?.toInt() ?: 0
                ),
                currentLap = 1,
                totalLaps = GameConstants.DEFAULT_TOTAL_LAPS,
                endlessMode = false,
                lapTimeSec = 0f,
                bestLapSec = 0f,
                sectorIndex = 1,
                totalDistanceM = 0f,
                navCurvePreview = emptyList(),
                navInstruction = "FOLLOW HIGHWAY",
                navDistanceM = GameConstants.LAP_LENGTH_M.toInt(),
                isRerouting = false,
                rerouteTimer = 0f,
                damageFlashAlpha = 0f,
                wreckSlowMo = false,
                bustedSlowMo = false,
                heatLevel = 0,
                maxHeatReached = 0,
                policeUnits = emptyList(),
                bestSpeedThisRaceMph = 0,
                stealthGraceSec = 0f
            )
        liveRenderState = raceStartState
        _state.value = raceStartState
    }

    /** Resumes straight from 3-Lap Victory modal into continuous Endless Loop Mode. */
    fun continueEndlessMode() {
        endlessMode = true
        finishFlag = false
        currentLap = (totalLaps + 1).coerceAtLeast(currentLap)
        lapStartTimeSec = liveRenderState.raceTimeSec
        lapTimeCreditSec = 0f
        music.intensity = if (heatLevel >= 2) MusicIntensity.PURSUIT else MusicIntensity.RACE
        music.slowMo = false
        music.setPaused(false)
        sfx.playRaceLaunch()
        pushBanner("ENDLESS MODE", "KEEP PUSHING • ALL SYSTEMS LIVE", Color(0xFF22D3EE), 1.8f)
        liveRenderState = liveRenderState.copy(
            overlay = RashOverlay.None,
            endlessMode = true,
            currentLap = currentLap
        )
        _state.update {
            it.copy(
                overlay = RashOverlay.None,
                endlessMode = true,
                currentLap = currentLap,
                eventBanner = "ENDLESS MODE",
                eventBannerSub = "KEEP PUSHING • ALL SYSTEMS LIVE",
                eventBannerColor = Color(0xFF22D3EE)
            )
        }
    }

    private fun handlePettyBlockEngaged(engaged: TrafficCar, playerX: Float) {
        val pan = ((engaged.x - playerX) * 1.4f).coerceIn(-0.85f, 0.85f)
        sfx.playPettyHonk(pan)
        reactionPip = PettyReactionPip(
            aiVehicleId = engaged.id,
            driverLine = SignalTrapAiEngine.pickBlockLine(engaged.id, engaged.isRival),
            isBaited = false,
            remainingSec = signalTrapConfig.pipDurationSec,
            maxSec = signalTrapConfig.pipDurationSec,
            carColor = engaged.color,
            kind = engaged.kind
        )
        signalTrapBus.emit(
            SignalTrapEvent.OnPettyBlockEngaged(
                aiVehicleId = engaged.id,
                carColor = engaged.color,
                kind = engaged.kind,
                isBaited = false
            )
        )
        emitPopup("BLOCKED!", "BLUFF OR BRAKE", Color(0xFFF59E0B))
    }

    /**
     * Toggles Left/Right turn signal (or cancels if already active).
     * Immediately locks the closest adjacent-lane sedan into Petty Blocker mode and shows the 1.5s PIP.
     */
    fun toggleTurnSignal(dir: SignalDirection) {
        val next = if (activeSignal == dir) SignalDirection.NONE else dir
        if (activeSignal != SignalDirection.NONE && next == SignalDirection.NONE) {
            signalJustCancelled = true
        }
        activeSignal = next
        signalBlinkTimer = 0f
        signalBlinkOn = next != SignalDirection.NONE
        sfx.playSignalTick(next != SignalDirection.NONE)
        signalTrapBus.emit(
            SignalTrapEvent.OnTurnSignalToggled(
                dir = if (next == SignalDirection.NONE) dir else next,
                isActive = next != SignalDirection.NONE
            )
        )
        val curS = _state.value
        val liveS = liveRenderState
        var updatedTraffic = curS.traffic
        var blockerCount = curS.signalTrap.activeBlockerCount
        if (next != SignalDirection.NONE) {
            val lockedNow = trafficPool.lockClosestAdjacentBlockerNow(
                playerX = liveS.playerX,
                playerZ = liveS.playerZ,
                playerSpeedMph = liveS.playerSpeed,
                dir = next
            ) { engaged ->
                handlePettyBlockEngaged(engaged, liveS.playerX)
            }
            if (lockedNow) {
                simTraffic = trafficPool.currentList().toMutableList()
                updatedTraffic = simTraffic.toList()
                blockerCount = updatedTraffic.count { it.aiState == PettyAiState.SPEED_MATCH_BLOCK }
            }
        }
        _state.update {
            it.copy(
                traffic = updatedTraffic,
                signalTrap = it.signalTrap.copy(
                    activeSignal = activeSignal,
                    signalBlinkOn = signalBlinkOn,
                    activeBlockerCount = blockerCount,
                    reactionPip = reactionPip
                )
            )
        }
        liveRenderState = liveRenderState.copy(
            traffic = updatedTraffic,
            signalTrap = liveRenderState.signalTrap.copy(
                activeSignal = activeSignal,
                signalBlinkOn = signalBlinkOn,
                activeBlockerCount = blockerCount,
                reactionPip = reactionPip
            )
        )
    }

    fun toggleMuteAll() {
        val cur = _state.value
        val anyOn = cur.soundEnabled || cur.engineEnabled || cur.musicEnabled
        val next = !anyOn
        sfx.soundEnabled = next
        sfx.engineEnabled = next
        music.musicEnabled = next
        prefsRepo.saveBoolean("sound", next)
        prefsRepo.saveBoolean("engine_enabled", next)
        prefsRepo.saveBoolean("music_enabled", next)
        _state.update {
            it.copy(
                soundEnabled = next,
                engineEnabled = next,
                musicEnabled = next
            )
        }
        liveRenderState = _state.value
        if (next) sfx.playTabClick()
    }

    fun openTracks() {
        sfx.playNavOpen()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.TRACKS,
                overlay = RashOverlay.None,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun openGarage() {
        sfx.playNavOpen()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.GARAGE,
                overlay = RashOverlay.None,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun openProfile() {
        sfx.playNavOpen()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        _state.update {
            it.copy(
                screen = RashScreen.PROFILE,
                overlay = RashOverlay.None,
                nowPlayingTrack = garageProfile.title,
                nowPlayingGenre = garageProfile.genre.name.replace('_', ' ')
            )
        }
    }

    fun updateRiderName(rawName: String) {
        val clean = rawName.trim().uppercase().replace(Regex("[^A-Z0-9 \\-_]"), "").take(18)
        if (clean.isEmpty()) return
        sfx.playDetentTick()
        val updated = _state.value.riderProfile.copy(riderName = clean)
        persistRiderProfile(updated)
        _state.update { it.copy(riderProfile = updated) }
    }

    fun goHome() {
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playNavBack()
        music.setTrack(garageProfile)
        music.intensity = MusicIntensity.MENU
        music.slowMo = false
        nitroHeld = false
        gasHeld = false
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
        nitroHeld = false
        gasHeld = false
        brakeHeld = false
        joystickActive = false
        joystickInputX = 0f
        joystickInputY = 0f
        joystickBraking = false
        _state.update {
            when (it.overlay) {
                RashOverlay.None -> {
                    sfx.playPauseToggle(paused = true)
                    sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
                    music.setPaused(true)
                    it.copy(overlay = RashOverlay.Paused, joystickDeflectionX = 0f, joystickDeflectionY = 0f)
                }
                RashOverlay.Paused -> {
                    sfx.playPauseToggle(paused = false)
                    music.setPaused(false)
                    it.copy(overlay = RashOverlay.None)
                }
                else -> it
            }
        }
    }

    fun openSettings() {
        sfx.playModalOpen()
        val cur = _state.value.overlay
        if (cur == RashOverlay.Paused) {
            settingsReturnOverlay = RashOverlay.Paused
        } else if (cur != RashOverlay.Settings) {
            settingsReturnOverlay = RashOverlay.None
        }
        _state.update { it.copy(overlay = RashOverlay.Settings) }
    }

    fun openControls() {
        sfx.playModalOpen()
        val cur = _state.value.overlay
        controlsReturnOverlay = if (cur == RashOverlay.Paused || cur == RashOverlay.Settings) cur else RashOverlay.None
        _state.update { it.copy(overlay = RashOverlay.Controls) }
    }

    fun closeOverlay() {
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
        if (cur == RashOverlay.Paused && next == RashOverlay.None) {
            sfx.playPauseToggle(paused = false)
        } else {
            sfx.playModalClose()
        }
        if (next == RashOverlay.None) {
            music.setPaused(false)
        }
        _state.update { it.copy(overlay = next) }
    }

    fun previewBikeEngine(bikeId: Int) {
        val bike = RashCatalog.bikeByIdOrNull(bikeId) ?: return
        sfx.playBikeEnginePreview(bike.engine)
    }

    fun previewActiveEngine() {
        sfx.playBikeEnginePreview(cachedBike.engine)
    }

    fun previewImpactSfx() {
        sfx.playPreviewImpact()
    }

    fun previewSirenSfx() {
        sfx.playPreviewSiren()
    }

    fun previewBustedSfx() {
        sfx.playPreviewBusted()
    }

    fun previewVictorySfx() {
        sfx.playPreviewVictory()
    }

    fun previewRadioSfx() {
        sfx.playPreviewRadio()
    }

    fun previewBulletSfx() {
        sfx.playPreviewBullet()
    }

    fun playUiTabClick() {
        sfx.playTabClick()
    }

    fun selectOrBuyBike(bikeId: Int) {
        val bike = RashCatalog.bikeByIdOrNull(bikeId) ?: return
        val s = _state.value
        if (bikeId in s.ownedBikeIds) {
            cachedBike = bike
            sfx.setEngineSpec(bike.engine)
            sfx.playGarageEquip()
            sfx.playBikeEnginePreview(bike.engine)
            _state.update { it.copy(playerBikeId = bikeId) }
            persistEconomy()
        } else if (s.cash >= bike.price) {
            sfx.playGaragePurchase()
            cachedBike = bike
            sfx.setEngineSpec(bike.engine)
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
            sfx.playGarageEquip()
            cachedOp = op
            _state.update { it.copy(selectedOperatorId = operatorId) }
            persistEconomy()
        } else if (s.cash >= op.price) {
            sfx.playGaragePurchase()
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
            sfx.playGarageEquip()
            _state.update { it.copy(equippedWeapon = weapon) }
            persistEconomy()
        } else if (s.cash >= weapon.price) {
            sfx.playGaragePurchase()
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
            "tires" -> s.tiresLevel
            "handling" -> s.handlingLevel
            "brakes" -> s.brakesLevel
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
                "tires" -> it.copy(cash = it.cash - cost, tiresLevel = cur + 1)
                "handling" -> it.copy(cash = it.cash - cost, handlingLevel = cur + 1)
                "brakes" -> it.copy(cash = it.cash - cost, brakesLevel = cur + 1)
                "armor" -> it.copy(cash = it.cash - cost, armorLevel = cur + 1)
                else -> it.copy(cash = it.cash - cost, nitroLevel = cur + 1)
            }
        }
        persistEconomy()
    }

    fun toggleSound() {
        val next = !_state.value.soundEnabled
        sfx.soundEnabled = next
        prefsRepo.saveBoolean("sound", next)
        _state.update { it.copy(soundEnabled = next) }
        if (next) sfx.playSfxPreview()
    }

    fun toggleEngine() {
        val next = !_state.value.engineEnabled
        sfx.engineEnabled = next
        prefsRepo.saveBoolean("engine_enabled", next)
        _state.update { it.copy(engineEnabled = next) }
        if (next) sfx.playEnginePreview()
    }

    fun setEngineVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.engineVolume = clamped
        prefsRepo.saveFloat("engine_volume", clamped)
        _state.update { it.copy(engineVolume = clamped) }
        sfx.playEnginePreview()
    }

    fun toggleMusic() {
        val next = !_state.value.musicEnabled
        sfx.playTabClick()
        music.musicEnabled = next
        prefsRepo.saveBoolean("music_enabled", next)
        _state.update { it.copy(musicEnabled = next) }
    }

    fun setMusicVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        music.musicVolume = clamped
        prefsRepo.saveFloat("music_volume", clamped)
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
            gasHeld = false
            brakeHeld = false
            draggingSteer = false
            steerInput = 0f
            steerBtnInput = 0f
            joystickActive = false
            joystickInputX = 0f
            joystickInputY = 0f
            joystickBraking = false
            music.setPaused(true)
            sfx.setPaused(true)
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
            sfx.setPaused(false)
            appPausedFlow.value = false
        }
    }

    fun toggleHaptics() {
        val next = !_state.value.hapticsEnabled
        sfx.hapticsEnabled = next
        prefsRepo.saveBoolean("haptics", next)
        _state.update { it.copy(hapticsEnabled = next) }
        if (next) sfx.playHapticPreview()
    }

    fun toggleCalmMode() {
        val next = !_state.value.calmMode
        sfx.playDetentTick()
        prefsRepo.saveBoolean("calm_mode", next)
        _state.update { it.copy(calmMode = next) }
    }

    fun setGraphicsQuality(quality: RashGraphicsQuality) {
        sfx.playDetentTick()
        prefsRepo.saveString("graphics_quality", quality.name)
        _state.update { it.copy(graphicsQuality = quality) }
    }

    fun setDifficulty(difficulty: RashDifficulty) {
        sfx.playDifficultyStep(difficulty.tier)
        prefsRepo.saveString("difficulty", difficulty.name)
        _state.update { it.copy(difficulty = difficulty) }
    }

    fun setSfxVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.sfxVolume = clamped
        prefsRepo.saveFloat("sfx_volume", clamped)
        _state.update { it.copy(sfxVolume = clamped) }
        sfx.playSfxPreview()
    }

    fun setHapticIntensity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.hapticIntensity = clamped
        prefsRepo.saveFloat("haptic_intensity", clamped)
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
        var next = _state.value.controlConfig
        _state.update { cur ->
            next = transform(cur.controlConfig)
            cur.copy(controlConfig = next)
        }
        persistControlConfig(next)
        liveRenderState = liveRenderState.copy(controlConfig = next)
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
        updateControlConfig { cur -> RashControlPresets.forPreset(preset, cur, tiltRawDeg) }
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
        lastHudEmitNs = 0L
        stepFrame(dt.coerceIn(0.006f, 0.032f))
    }

    internal fun equipForTest(
        bikeId: Int,
        weapon: RashWeapon,
        engineLvl: Int = 0,
        armorLvl: Int = 0,
        nitroLvl: Int = 0,
        tiresLvl: Int = 0,
        handlingLvl: Int = 0,
        brakesLvl: Int = 0
    ) {
        _state.update {
            it.copy(
                cash = max(it.cash, 600),
                playerBikeId = bikeId,
                ownedBikeIds = it.ownedBikeIds + bikeId,
                equippedWeapon = weapon,
                ownedWeapons = it.ownedWeapons + weapon,
                engineLevel = engineLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                tiresLevel = tiresLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                handlingLevel = handlingLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                brakesLevel = brakesLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                armorLevel = armorLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL),
                nitroLevel = nitroLvl.coerceIn(0, RashCatalog.MAX_UPGRADE_LEVEL)
            )
        }
        liveRenderState = _state.value
    }

    internal fun triggerBustForTest() {
        finishFail("BUSTED", _state.value.raceCashEarned)
    }

    internal fun triggerWreckForTest() {
        finishFail("WRECKED", _state.value.raceCashEarned)
    }

    internal fun setHeatScoreForTest(score: Float) {
        heatScore = score.coerceIn(0f, 3.4f)
        heatLevel = when {
            heatScore >= 2.20f -> 3
            heatScore >= 1.15f -> 2
            heatScore >= 0.35f -> 1
            else -> 0
        }
        if (heatLevel > maxHeatReached) maxHeatReached = heatLevel
    }

    internal fun forceLapCompletionForTest() {
        val targetZ = GameConstants.LAP_LENGTH_M * totalLaps + 5f
        liveRenderState = liveRenderState.copy(playerZ = targetZ, totalDistanceM = targetZ)
        stepFrame(0.016f)
    }

    internal fun applyDirectDamageForTest(dmg: Int) {
        _state.update { cur ->
            val nextHp = (cur.playerHp - dmg).coerceAtLeast(0)
            cur.copy(playerHp = nextHp)
        }
        liveRenderState = liveRenderState.copy(playerHp = _state.value.playerHp)
        if (_state.value.playerHp <= 0 && !wreckSlowMo) {
            wreckSlowMo = true
            wreckSlowMoTimer = GameConstants.WRECKED_SLOWMO_SEC
            liveRenderState = liveRenderState.copy(wreckSlowMo = true)
            _state.update { it.copy(wreckSlowMo = true) }
        }
    }

    internal fun triggerFinishForTest(place: Int = 1) {
        val s = _state.value
        val finishZ = max(s.playerZ, curTrack.lengthMeters)
        liveRenderState = liveRenderState.copy(playerZ = finishZ)
        for (i in simRivals.indices) {
            val r = simRivals[i]
            if (!r.isCop) {
                simRivals[i] = r.copy(z = if (i < place - 1) finishZ + 50f else finishZ - 40f)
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

    internal fun triggerFailForTest(reason: String = "WRECKED") {
        finishFail(reason, liveRenderState.raceCashEarned)
    }

    internal fun setContractsForTest(contracts: List<MissionContract>) {
        val today = todayEpochDay()
        _state.update { it.copy(activeContracts = contracts, contractEpochDay = today) }
        persistLiveOps()
    }

    private fun chooseNextPickupKind(slotIdx: Int, hpFrac: Float, currentHeat: Int): PickupKind {
        val healthCount = simPickups.count { it.kind == PickupKind.HEALTH }
        val stealthCount = simPickups.count { it.kind == PickupKind.LOSE_POLICE }
        if (currentHeat >= 1 && stealthCount == 0) return PickupKind.LOSE_POLICE
        if (hpFrac < 0.72f && healthCount == 0) return PickupKind.HEALTH
        if (currentHeat >= 1 && stealthCount < 2 && slotIdx % 2 == 1) return PickupKind.LOSE_POLICE
        if (hpFrac < 0.88f && healthCount < 2 && slotIdx % 3 == 1) return PickupKind.HEALTH
        return when (slotIdx % 6) {
            1, 5 -> PickupKind.HEALTH
            3 -> PickupKind.LOSE_POLICE
            else -> PickupKind.NITRO
        }
    }

    internal fun setPickupsForTest(pickups: List<NitroPickup>) {
        simPickups = pickups.toMutableList()
        cachedPickupsSnap = simPickups.toList()
        pickupsDirty = false
        _state.update { it.copy(nitroPickups = cachedPickupsSnap) }
        liveRenderState = liveRenderState.copy(nitroPickups = cachedPickupsSnap)
    }

    // --- Monetization, Storefront, LiveOps & Cosmetic Customization ---

    fun openStore() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.Store, lastStoreBanner = null) }
    }

    fun openRoadPass() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.RoadPass) }
    }

    fun openContracts() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.Contracts) }
    }

    fun openDailyCalendar() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.DailyCalendar) }
    }

    fun openHowToPlay() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.HowToPlay) }
    }

    fun openDailyEvent() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.DailyEvent) }
    }

    fun dismissOverlay() {
        sfx.playTabClick()
        _state.update { it.copy(overlay = RashOverlay.None, lastStoreBanner = null) }
    }

    fun purchaseStoreProduct(productId: String): Boolean {
        val product = RashMonetizationCatalog.storeProducts.firstOrNull { it.id == productId } ?: return false
        val s = _state.value
        if (product.isOneTime && product.kind == StoreProductKind.STARTER_BUNDLE && s.starterPackPurchased) return false
        val receipt = billingPort.purchase(product)
        if (!receipt.success) return false

        val nextPaints = product.bonusPaintId?.let { s.ownedPaintIds + it } ?: s.ownedPaintIds
        val nextGlows = product.bonusUnderglowId?.let { s.ownedUnderglowIds + it } ?: s.ownedUnderglowIds
        val nextStarter = s.starterPackPurchased || (product.kind == StoreProductKind.STARTER_BUNDLE)
        val nextVip = s.vipActive || product.grantsVip
        val nextPassVip = s.roadPassVipUnlocked || product.grantsRoadPassVip

        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                tokens = it.tokens + product.tokensGrant,
                cash = it.cash + product.cashGrant,
                vipActive = nextVip,
                roadPassVipUnlocked = nextPassVip,
                starterPackPurchased = nextStarter,
                ownedPaintIds = nextPaints,
                selectedPaintId = product.bonusPaintId ?: it.selectedPaintId,
                ownedUnderglowIds = nextGlows,
                selectedUnderglowId = product.bonusUnderglowId ?: it.selectedUnderglowId,
                riderProfile = it.riderProfile.copy(
                    totalCrownsEarnedCareer = it.riderProfile.totalCrownsEarnedCareer + product.tokensGrant
                ),
                lastStoreBanner = "${receipt.message} (${receipt.transactionId})"
            )
        }
        persistEconomy()
        persistRiderProfile(_state.value.riderProfile)
        persistLiveOps()
        return true
    }

    fun buyOrEquipPaint(paintId: String): Boolean {
        val spec = RashMonetizationCatalog.paintById(paintId)
        val s = _state.value
        if (spec.id in s.ownedPaintIds) {
            sfx.playTabClick()
            _state.update { it.copy(selectedPaintId = spec.id) }
            persistLiveOps()
            return true
        }
        if (spec.isVipExclusive && !s.vipActive) return false
        if (spec.priceTokens > 0 && s.tokens < spec.priceTokens) return false
        if (spec.priceCash > 0 && s.cash < spec.priceCash) return false
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                tokens = it.tokens - spec.priceTokens,
                cash = it.cash - spec.priceCash,
                ownedPaintIds = it.ownedPaintIds + spec.id,
                selectedPaintId = spec.id
            )
        }
        persistEconomy()
        persistLiveOps()
        return true
    }

    fun buyOrEquipUnderglow(glowId: String): Boolean {
        val spec = RashMonetizationCatalog.underglowById(glowId)
        val s = _state.value
        if (spec.id in s.ownedUnderglowIds) {
            sfx.playTabClick()
            _state.update { it.copy(selectedUnderglowId = spec.id) }
            persistLiveOps()
            return true
        }
        if (spec.isVipExclusive && !s.vipActive) return false
        if (spec.priceTokens > 0 && s.tokens < spec.priceTokens) return false
        if (spec.priceCash > 0 && s.cash < spec.priceCash) return false
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                tokens = it.tokens - spec.priceTokens,
                cash = it.cash - spec.priceCash,
                ownedUnderglowIds = it.ownedUnderglowIds + spec.id,
                selectedUnderglowId = spec.id
            )
        }
        persistEconomy()
        persistLiveOps()
        return true
    }

    fun buyOrEquipNitroFlame(flameId: String): Boolean {
        val spec = RashMonetizationCatalog.nitroFlameById(flameId)
        val s = _state.value
        if (spec.id in s.ownedNitroFlameIds) {
            sfx.playTabClick()
            _state.update { it.copy(selectedNitroFlameId = spec.id) }
            persistLiveOps()
            return true
        }
        if (spec.priceTokens > 0 && s.tokens < spec.priceTokens) return false
        if (spec.priceCash > 0 && s.cash < spec.priceCash) return false
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                tokens = it.tokens - spec.priceTokens,
                cash = it.cash - spec.priceCash,
                ownedNitroFlameIds = it.ownedNitroFlameIds + spec.id,
                selectedNitroFlameId = spec.id
            )
        }
        persistEconomy()
        persistLiveOps()
        return true
    }

    fun setVanityPlate(raw: String) {
        val cleaned = raw.trim().uppercase().replace(Regex("[^A-Z0-9 \\-]"), "").trim().take(8).ifBlank { "APEX 01" }
        _state.update { it.copy(vanityPlateText = cleaned) }
        persistLiveOps()
    }

    fun claimPassReward(tier: Int, vipTrack: Boolean): Boolean {
        val tierSpec = RashMonetizationCatalog.roadPassTiers.firstOrNull { it.tier == tier } ?: return false
        val s = _state.value
        if (s.roadPassXp < tierSpec.xpRequired) return false
        if (vipTrack && !s.roadPassVipUnlocked) return false
        if (vipTrack && tier in s.claimedVipPassTiers) return false
        if (!vipTrack && tier in s.claimedFreePassTiers) return false

        val kind = if (vipTrack) tierSpec.vipKind else tierSpec.freeKind
        val amount = if (vipTrack) tierSpec.vipAmount else tierSpec.freeAmount
        val itemId = if (vipTrack) tierSpec.vipItemId else tierSpec.freeItemId

        val addCash = if (kind == RoadPassRewardKind.CASH) amount else 0
        val addTokens = if (kind == RoadPassRewardKind.TOKENS) amount else 0
        val nextPaints = if (kind == RoadPassRewardKind.PAINT && itemId.isNotBlank()) s.ownedPaintIds + itemId else s.ownedPaintIds
        val nextGlows = if (kind == RoadPassRewardKind.UNDERGLOW && itemId.isNotBlank()) s.ownedUnderglowIds + itemId else s.ownedUnderglowIds
        val nextFlames = if (kind == RoadPassRewardKind.NITRO_FLAME && itemId.isNotBlank()) s.ownedNitroFlameIds + itemId else s.ownedNitroFlameIds

        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                cash = it.cash + addCash,
                tokens = it.tokens + addTokens,
                ownedPaintIds = nextPaints,
                ownedUnderglowIds = nextGlows,
                ownedNitroFlameIds = nextFlames,
                claimedFreePassTiers = if (!vipTrack) it.claimedFreePassTiers + tier else it.claimedFreePassTiers,
                claimedVipPassTiers = if (vipTrack) it.claimedVipPassTiers + tier else it.claimedVipPassTiers,
                riderProfile = it.riderProfile.copy(
                    totalCrownsEarnedCareer = it.riderProfile.totalCrownsEarnedCareer + addTokens
                )
            )
        }
        persistEconomy()
        persistRiderProfile(_state.value.riderProfile)
        persistLiveOps()
        return true
    }

    fun claimContract(kind: ContractKind): Boolean {
        val s = _state.value
        val target = s.activeContracts.firstOrNull { it.kind == kind && it.isClaimable } ?: return false
        sfx.playGaragePurchase()
        val updated = s.activeContracts.map { if (it.kind == target.kind) it.copy(claimed = true) else it }
        _state.update {
            it.copy(
                cash = it.cash + target.kind.rewardCash,
                tokens = it.tokens + target.kind.rewardTokens,
                roadPassXp = it.roadPassXp + target.kind.rewardPassXp,
                activeContracts = updated,
                riderProfile = it.riderProfile.copy(
                    totalCrownsEarnedCareer = it.riderProfile.totalCrownsEarnedCareer + target.kind.rewardTokens
                )
            )
        }
        persistEconomy()
        persistRiderProfile(_state.value.riderProfile)
        persistLiveOps()
        return true
    }

    fun claimDailyLoginReward(): Boolean {
        val today = todayEpochDay()
        val s = _state.value
        if (s.lastLoginClaimEpochDay == today) return false
        val daySlot = s.loginStreakDay.coerceIn(0, 6)
        val reward = RashMonetizationCatalog.dailyCalendar[daySlot]
        val mult = if (s.vipActive) 2 else 1
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                cash = it.cash + reward.rewardCash * mult,
                tokens = it.tokens + reward.rewardTokens * mult,
                roadPassXp = it.roadPassXp + reward.rewardPassXp,
                loginStreakDay = (daySlot + 1) % 7,
                lastLoginClaimEpochDay = today,
                riderProfile = it.riderProfile.copy(
                    totalCrownsEarnedCareer = it.riderProfile.totalCrownsEarnedCareer + reward.rewardTokens * mult
                )
            )
        }
        persistEconomy()
        persistRiderProfile(_state.value.riderProfile)
        persistLiveOps()
        return true
    }

    fun claimDailySupplyCrate(): Boolean {
        val today = todayEpochDay()
        val s = _state.value
        if (s.dailySupplySpinDay == today) return false
        if (!rewardedOfferPort.grantOffer(RewardedPlacement.DAILY_SUPPLY_DROP)) return false
        val mult = if (s.vipActive) 2 else 1
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                cash = it.cash + 1200 * mult,
                tokens = it.tokens + 5 * mult,
                roadPassXp = it.roadPassXp + 90,
                dailySupplySpinDay = today,
                lastStoreBanner = "SUPPLY CRATE CLAIMED: +$${1200 * mult} & +${5 * mult} CROWNS!"
            )
        }
        persistEconomy()
        persistLiveOps()
        return true
    }

    fun claimPostRaceDoubleCash(): Boolean {
        val s = _state.value
        val ov = s.overlay as? RashOverlay.RaceFinish ?: return false
        if (ov.doubleCashClaimed) return false
        if (!rewardedOfferPort.grantOffer(RewardedPlacement.POST_RACE_DOUBLE_CASH)) return false
        val extra = ov.prizeCash
        sfx.playGaragePurchase()
        _state.update {
            it.copy(
                cash = it.cash + extra,
                overlay = ov.copy(
                    totalCashEarned = ov.totalCashEarned + extra,
                    doubleCashClaimed = true
                )
            )
        }
        persistEconomy()
        return true
    }

    fun continueRaceWithEmergencyRepair(): Boolean {
        val s = _state.value
        val ov = s.overlay as? RashOverlay.RaceFail ?: return false
        val today = todayEpochDay()
        val useFreeVip = s.vipActive && s.vipDailyReviveDay != today
        val cost = if (useFreeVip) 0 else ov.continueCostTokens
        if (!useFreeVip && s.tokens < cost) return false

        sfx.playGaragePurchase()
        wreckSlowMo = false
        bustedSlowMo = false
        heatScore = 0f
        heatLevel = 0
        policePool.resetForRace()
        invulnTimer = 3.0f
        _state.update {
            it.copy(
                tokens = it.tokens - cost,
                playerHp = it.playerMaxHp,
                copHeat = 0f,
                bustMeter = 0f,
                heatLevel = 0,
                sirenActive = false,
                policeUnits = emptyList(),
                wreckSlowMo = false,
                bustedSlowMo = false,
                crashTimer = 0f,
                invulnTimer = 3.0f,
                continuesUsedThisRace = it.continuesUsedThisRace + 1,
                vipDailyReviveDay = if (useFreeVip) today else it.vipDailyReviveDay,
                overlay = RashOverlay.None,
                eventBanner = "EMERGENCY REPAIR!",
                eventBannerSub = "FULL CHASSIS RESTORED • CLEAR HEAT",
                eventBannerColor = Color(0xFF34D399)
            )
        }
        liveRenderState = _state.value
        persistLiveOps()
        return true
    }

    fun advanceFtueStep() {
        val s = _state.value
        val next = (s.ftueStep + 1).coerceAtMost(3)
        val done = next >= 3
        _state.update { it.copy(ftueStep = next, tutorialCompleted = it.tutorialCompleted || done) }
        if (done) persistLiveOps()
    }

    fun completeFtueTutorial() {
        _state.update { it.copy(ftueStep = 3, tutorialCompleted = true) }
        persistLiveOps()
    }

    internal fun setCashForTest(amount: Int) {
        val clamped = amount.coerceAtLeast(0)
        prefsRepo.saveInt("cash", clamped)
        _state.update { it.copy(cash = clamped) }
    }

    internal fun setTokensForTest(amount: Int) {
        val clamped = amount.coerceAtLeast(0)
        _state.update { it.copy(tokens = clamped) }
        persistLiveOps()
    }

    override fun onCleared() {
        super.onCleared()
        loopJob?.cancel()
        music.onAudioFocusStateChanged = null
        sfx.onImpactDuck = null
        music.release()
        sfx.release()
    }
}
