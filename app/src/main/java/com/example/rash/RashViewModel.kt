package com.example.rash

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.SoundEffects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val prefs = application.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
    private val sfx = SoundEffects(application.applicationContext)

    private val _state = MutableStateFlow(RashUiState())
    val state: StateFlow<RashUiState> = _state.asStateFlow()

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
    private var finishFlag = false

    private var simRivals = mutableListOf<RivalRider>()
    private var simTraffic = mutableListOf<TrafficCar>()
    private var simHazards = mutableListOf<RoadHazard>()
    private var simSparks = mutableListOf<RashSpark>()
    private var simPopups = mutableListOf<RashPopup>()
    private var simSegments: List<TrackSegment> = emptyList()
    private var curTrack: RashTrack = RashCatalog.tracks.first()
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
    private var prevHeatStars = 0
    private var radioCallout: String? = null
    private var radioTimer = 0f
    private var simForks: List<RouteForkZone> = emptyList()
    private var activeBranch: RouteBranch = RouteBranch.MAIN
    private var activeForkIndex: Int = -1
    private var lastForkCommittedIdx: Int = -1
    private var shortcutsTaken: Int = 0

    init {
        loadPersistentData()
        startLoop()
    }

    private fun loadPersistentData() {
        val sound = prefs.getBoolean("sound", true)
        val haptics = prefs.getBoolean("haptics", true)
        val sfxVol = prefs.getFloat("sfx_volume", 0.85f).coerceIn(0f, 1f)
        val hapticInt = prefs.getFloat("haptic_intensity", 0.85f).coerceIn(0f, 1f)
        val calmMode = prefs.getBoolean("calm_mode", false)
        sfx.soundEnabled = sound
        sfx.hapticsEnabled = haptics
        sfx.sfxVolume = sfxVol
        sfx.hapticIntensity = hapticInt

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

        _state.update {
            it.copy(
                soundEnabled = sound,
                hapticsEnabled = haptics,
                sfxVolume = sfxVol,
                hapticIntensity = hapticInt,
                calmMode = calmMode,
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
                trackLength = curTrack.lengthMeters
            )
        }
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

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch(Dispatchers.Default) {
            var lastNs = System.nanoTime()
            val targetIntervalNs = 16_666_667L // Rock-solid 60.0 FPS interval
            while (isActive) {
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

    private fun stepFrame(realDt: Float) {
        val s = _state.value
        if (s.screen != RashScreen.RACE || s.overlay != RashOverlay.None) {
            sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
            return
        }

        // Hit-stop punch for heavy melee crits and takedowns
        if (hitStopTimer > 0f) {
            hitStopTimer -= realDt
            updateFx(realDt * 0.35f)
            _state.update {
                it.copy(
                    sparks = simSparks.toList(),
                    popups = simPopups.toList(),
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

        val bike = RashCatalog.bikes.firstOrNull { it.id == s.playerBikeId } ?: RashCatalog.bikes.first()
        val op = RashCatalog.operators.firstOrNull { it.id == s.selectedOperatorId } ?: RashCatalog.operators.first()
        val topSpeed = bike.baseTopSpeed + s.engineLevel * 8.5f + op.speedBonusMph
        val accel = bike.baseAccel + s.engineLevel * 5.2f
        val handling = bike.baseHandling + s.engineLevel * 0.04f
        val nitroDurFactor = bike.baseNitro + s.nitroLevel * 0.14f

        var playerX = s.playerX
        var playerZ = s.playerZ
        var speed = s.playerSpeed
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

        val isNitro = nitroHeld && nitroFuel > 0.04f && crashTimer <= 0f && !brakeHeld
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
        val surfaceGrip = when {
            offRoad -> (0.52f * bike.offRoadMult * effTrackGrip).coerceIn(0.42f, 1.05f)
            curTrack.biome.wetAsphalt && !effInTunnel -> (0.88f * effTrackGrip * dirtBonus).coerceIn(0.62f, 1.05f)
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
                    finishFail("WRECKED", raceCash)
                    return
                }
            }
        } else {
            // 1. Real 6-Speed Gearbox & Torque Curve
            val gearTopFrac = floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f, 0.86f, 1.04f)
            val gearMaxMph = topSpeed * gearTopFrac[(gear - 1).coerceIn(0, 5)]
            val prevGearMin = if (gear <= 1) 0f else topSpeed * gearTopFrac[gear - 2] * 0.78f
            rpm = ((speed - prevGearMin) / (gearMaxMph - prevGearMin).coerceAtLeast(18f)).coerceIn(0.18f, 1.0f)

            if (rpm >= 0.96f && gear < 6 && !brakeHeld && playerY <= 0.05f) {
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
                brakeHeld -> 0.48f // rider sits upright air-braking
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
                brakeHeld -> 0f
                else -> topSpeed
            }
            val torqueMult = (0.72f + 0.52f * (1f - abs(rpm - 0.72f))).coerceIn(0.55f, 1.24f)
            val tractionFactor = if (playerY > 0.08f) 0.12f else surfaceGrip
            val prevSpeed = speed

            if (isNitro) {
                nitroFuel = (nitroFuel - rawDt / (2.5f * nitroDurFactor)).coerceAtLeast(0f)
                speed += ((accel + 78f) * tractionFactor + dragAndHillMphS * 0.28f) * rawDt
            } else {
                val branchNitroBonus = activeBranchSpec?.nitroGainBonus ?: 0f
                nitroFuel = (nitroFuel + (0.08f + branchNitroBonus) * rawDt).coerceAtMost(1f)
                if (brakeHeld && playerY <= 0.05f) {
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

            // Weight transfer pitch (wheelie squat on hard accel/nitro, dive on hard braking!)
            val desiredPitch = (accelG * 0.9f + if (isNitro) 0.38f else if (brakeHeld) -0.82f else 0f).coerceIn(-1f, 1f)
            pitch += (desiredPitch - pitch) * min(1f, rawDt * 9f)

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
            val targetSteer = when {
                steerBtnInput != 0f -> steerBtnInput
                draggingSteer -> steerInput
                else -> 0f
            }
            val speedNorm = (speed / 150f).coerceIn(0f, 1.45f)
            // Higher speed = silky progressive gyroscopic poise to prevent twitchy 280+ mph crashes
            val gyroScale = (1.15f - speedNorm * 0.30f).coerceIn(0.68f, 1.15f)
            val desiredLean = (targetSteer * 0.94f).coerceIn(-1f, 1f)
            val leanSpring = 52f * handling * gyroScale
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
            val rawLongDemand = abs(accelG) * 0.65f + (if (brakeHeld && speed > 60f) 0.55f else 0f)
            gripLoad = (sqrt(rawLatDemand * rawLatDemand + rawLongDemand * rawLongDemand) / surfaceGrip).coerceIn(0f, 1.35f)

            val overLimit = (gripLoad - 0.95f).coerceAtLeast(0f)
            val effectiveGrip = if (playerY > 0.08f) 0.24f else (surfaceGrip * (1f - overLimit * 0.22f)).coerceIn(0.45f, 1.15f)
            val maxLatSpeed = (2.35f + (speed / 220f) * 0.45f) * handling
            val targetLatVel = (lean * maxLatSpeed - centrifugal * (1f - abs(targetSteer) * 0.35f))
            val latResponse = if (offRoad) 6.5f else if (targetSteer == 0f) 13.5f else 11.8f
            lateralVel += (targetLatVel - lateralVel) * min(1f, rawDt * latResponse * effectiveGrip)
            playerX += lateralVel * rawDt

            // Eliminate harsh handlebar chatter — only subtle tire-limit feedback
            val targetWobble = if (playerY <= 0.05f && overLimit > 0.35f && speed > 120f) (overLimit * 0.18f).coerceAtMost(0.22f) else 0f
            wobbleAmp += (targetWobble - wobbleAmp) * min(1f, rawDt * 6.0f)

            // Combined tire slip ratio rises cleanly as traction circle saturates
            val slipDemand = ((gripLoad - 0.64f) * 1.1f + (if (offRoad && speed > 45f) 0.40f else 0f) + abs(lean - desiredLean) * 0.38f).coerceIn(0f, 1f)
            tireSlip += (slipDemand - tireSlip) * min(1f, rawDt * 8.5f)

            // Knee-slider / footpeg metallic sparks when dragging hard past full lean
            if (playerY <= 0.05f && abs(lean) > 0.84f && speed > 92f && Random.nextFloat() < 0.38f) {
                emitSparks(0.5f + (if (lean > 0f) 0.045f else -0.045f), 0.78f, 1, Color(0xFFFFCA62))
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

        // Slipstream slingshot pass whoosh when pulling out cleanly from a draft!
        if (prevDrafting && !drafting && speed > 105f && crashTimer <= 0f) {
            sfx.playSlipstreamPass()
        }
        prevDrafting = drafting

        // Real physical distance advance (scaled cleanly when taking a shorter shortcut branch!)
        val metersPerSec = speed * 0.44704f
        val branchProgressMult = if (activeBranchSpec != null) {
            (1f / activeBranchSpec.lengthFactor.coerceIn(0.75f, 1.10f))
        } else 1.0f
        playerZ += metersPerSec * branchProgressMult * rawDt
        if (speed.toInt() > topSpeedEver) topSpeedEver = speed.toInt()
        val skyOffset = s.skyOffset - seg.curve * (speed / 160f) * rawDt * 0.72f
        val comboTimer = (s.comboTimer - rawDt).coerceAtLeast(0f)
        val comboCount = if (comboTimer > 0f) s.comboCount else 0

        // Horn warning for oncoming cars or wandering cattle looming directly ahead
        if (hornCooldown <= 0f && crashTimer <= 0f && speed > 65f) {
            val carDanger = simTraffic.any { t ->
                val dz = t.z - playerZ
                t.oncoming && dz in 12f..38f && abs(t.x - playerX) < 0.25f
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

        // Spawn & update Traffic cars
        trafficSpawnAccum += metersPerSec * rawDt
        if (trafficSpawnAccum > (95f / curTrack.trafficDensity)) {
            trafficSpawnAccum = 0f
            spawnTraffic(playerZ)
        }
        val trafficIt = simTraffic.listIterator()
        while (trafficIt.hasNext()) {
            val car = trafficIt.next()
            val dz = car.z - playerZ
            val newZ = car.z + car.speed * 0.44704f * rawDt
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
            // Fair crash check with post-recovery grace window & ultra-high-speed hitbox forgiveness!
            val hitWidth = if (speed > 215f) 0.19f else 0.21f
            if (crashTimer <= 0f && invulnTimer <= 0f && dz in -3.8f..3.8f && dx < hitWidth) {
                val tierExtra = ((curTrack.difficultyTier - 1) * 1.5f).toInt()
                val rawDmg = (if (car.oncoming) 18 else 13) + tierExtra
                val heavyMitigation = if (bike.massKg >= 300f) 0.82f else 1.0f
                val dmg = (rawDmg * heavyMitigation).toInt().coerceAtLeast(8)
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
            // Near miss adrenaline reward + crisp bullet-time nudge at blistering speed!
            if (!nearMissed && crashTimer <= 0f && dz < -1.5f && dz > -10f && dx in 0.24f..0.48f && speed > 85f) {
                nearMissed = true
                raceNearMisses++
                raceCash += 25
                nitroFuel = (nitroFuel + 0.13f).coerceAtMost(1f)
                if (speed > 125f && !s.calmMode && slowMoTimer < 0.12f) {
                    slowMoTimer = 0.20f
                    shakeAmp = max(shakeAmp, 0.12f)
                }
                sfx.playRashNearMiss()
                emitPopup("NEAR MISS", "+$25", Color(0xFF5EE8FF))
            }
            trafficIt.set(car.copy(z = newZ, nearMissed = nearMissed))
        }

        // Update Real-World Road Hazards (Potholes, Cattle, Pedestrians, Landslides, Barricades, Traffic Signals)
        val hazIt = simHazards.listIterator()
        var upcomingHazardLabel: String? = null
        var upcomingHazardDist = Float.MAX_VALUE
        var upcomingHazardColor = Color(0xFFFFB74D)
        while (hazIt.hasNext()) {
            val hz = hazIt.next()
            val dz = hz.z - playerZ
            if (dz < -40f) {
                hazIt.remove()
                continue
            }
            val hzOnSameBranch = hz.branch == RouteBranch.MAIN || activeBranch == RouteBranch.MAIN || hz.branch == activeBranch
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
            val dx = abs(playerX - nx)

            val warnRange = (145f + (speed - 120f).coerceAtLeast(0f) * 0.65f).coerceAtMost(240f)
            if (!triggered && dz in 28f..warnRange && dz < upcomingHazardDist) {
                val warnInfo: Pair<String, Color>? = when (hz.kind) {
                    RoadHazardKind.CATTLE -> "CATTLE" to Color(0xFFFFB74D)
                    RoadHazardKind.LANDSLIDE -> "LANDSLIDE" to Color(0xFFFF8F2B)
                    RoadHazardKind.STUNT_RAMP -> "STUNT RAMP" to Color(0xFF4BE3FF)
                    RoadHazardKind.OIL_SLICK -> "OIL SLICK" to Color(0xFFA78BFA)
                    RoadHazardKind.ROADWORK_ZONE -> "ROADWORK" to Color(0xFFFF9F1C)
                    RoadHazardKind.BARRICADE -> "BARRICADE" to Color(0xFFFF4D5E)
                    RoadHazardKind.DOG_PACK -> "DOG PACK" to Color(0xFFFFCA62)
                    RoadHazardKind.WATER_PUDDLE -> "WATER" to Color(0xFF5EE8FF)
                    RoadHazardKind.SPEED_BREAKER -> "BUMP" to Color(0xFFFFD54F)
                    RoadHazardKind.TRAFFIC_SIGNAL -> if (nextPhase >= 6.0f) "RED SIGNAL" to Color(0xFFFF3852) else null
                    else -> null
                }
                if (warnInfo != null) {
                    upcomingHazardDist = dz
                    upcomingHazardLabel = warnInfo.first
                    upcomingHazardColor = warnInfo.second
                }
            }

            if (!triggered && dz in -2.6f..2.6f) {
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
                            pushBanner("CATTLE HIT!", "-18 INTEGRITY", Color(0xFFFF4F42), 1.0f)
                        } else if (dx in 0.20f..0.44f && speed > 75f && crashTimer <= 0f) {
                            triggered = true
                            raceCash += 45
                            raceNearMisses++
                            nitroFuel = (nitroFuel + 0.13f).coerceAtMost(1f)
                            sfx.playRashNearMiss()
                            emitPopup("CLOSE CALL!", "CATTLE +$45", Color(0xFF5EE8FF))
                        }
                    }
                    RoadHazardKind.PEDESTRIAN -> {
                        if (dx < 0.17f && playerY < 1.2f && crashTimer <= 0f && invulnTimer <= 0f) {
                            triggered = true
                            hp = (hp - 15).coerceAtLeast(0)
                            copHeat = (copHeat + 0.55f).coerceAtMost(1.0f)
                            crashTimer = 1.18f
                            shakeAmp = 0.64f
                            if (!s.calmMode) slowMoTimer = 0.52f
                            sfx.playRashSiren()
                            pushBanner("PEDESTRIAN HIT!", "POLICE ALERTED!", Color(0xFFFF3852), 1.2f)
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
                            shakeAmp = max(shakeAmp, 0.20f)
                            speed = (speed * 0.84f).coerceAtLeast(35f)
                            emitSparks(0.5f, 0.76f, 16, Color(0xFFFF3852))
                            sfx.playRashChainClang()
                            sfx.playRashSiren()
                            pushBanner("CHECKPOINT BREACHED!", "PURSUIT ENGAGED", Color(0xFFFF3852), 1.4f)
                        }
                    }
                    RoadHazardKind.TRAFFIC_SIGNAL -> {
                        // Signal cycle: 0..4.5s GREEN, 4.5..6.0s AMBER, 6.0..9.5s RED
                        val isRed = nextPhase >= 6.0f
                        if (isRed && speed > 55f) {
                            triggered = true
                            copHeat = 1.0f
                            sfx.playRashSiren()
                            pushBanner("SIGNAL JUMPED!", "INTERCEPTORS INBOUND", Color(0xFFFF3852), 1.3f)
                        } else if (speed > 155f) {
                            triggered = true
                            speedTrapsHit++
                            raceCash += 40
                            sfx.playRadarFlash()
                            emitPopup("SPEED TRAP!", "${curTrack.displaySpeed(speed)} ${curTrack.speedUnitLabel} +$40", Color(0xFF7BE8FF))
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
                            emitPopup("DOG PACK!", "-12 HP", Color(0xFFFF6B57))
                        } else if (dx in 0.20f..0.42f && speed > 65f && crashTimer <= 0f) {
                            triggered = true
                            raceCash += 40
                            raceNearMisses++
                            nitroFuel = (nitroFuel + 0.10f).coerceAtMost(1f)
                            sfx.playRashNearMiss()
                            emitPopup("CLOSE CALL!", "PACK +$40", Color(0xFF5EE8FF))
                        }
                    }
                    RoadHazardKind.STUNT_RAMP -> {
                        if (dx < 0.30f && playerY <= 0.18f && crashTimer <= 0f) {
                            triggered = true
                            playerVy = max(playerVy, 5.4f)
                            raceCash += 75
                            nitroFuel = (nitroFuel + 0.22f).coerceAtMost(1f)
                            if (!s.calmMode) slowMoTimer = 0.42f
                            sfx.playAirLaunch()
                            pushBanner("BIG AIR!", "STUNT RAMP +$75", Color(0xFF4BE3FF), 1.0f)
                        }
                    }
                }
            }
            hazIt.set(hz.copy(x = nx, vx = nvx, signalPhase = nextPhase, triggered = triggered))
        }

        // Update AI Rivals & Police Interceptors
        var anyCopClose = false
        var latestKillFeedEntry: String? = null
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
                if (wt <= 0f && !r.isCop) {
                    // Respawn rival back into race further behind/ahead so road stays exciting
                    r = r.copy(
                        hp = r.maxHp,
                        wrecked = false,
                        wreckSpin = 0f,
                        speed = r.baseSpeed,
                        x = if (Random.nextBoolean()) -0.48f else 0.48f,
                        z = max(playerZ - 140f, r.z)
                    )
                }
                simRivals[i] = r
                continue
            }

            // Tighter Tier-scaled rubber-banding AI so Tier 3-5 podiums feel earned & thrilling!
            val dz = r.z - playerZ
            val tierFactor = curTrack.difficultyTier.coerceIn(1, 5)
            val bossBoost = if (r.isBoss) 14f else 0f
            var targetSpeed = when {
                r.isCop -> {
                    if (copHeat > 0.25f) {
                        val chase = if (dz < -15f) speed + 38f else if (dz > 28f) speed - 22f else speed + 4f
                        chase.coerceIn(110f, topSpeed + 26f)
                    } else 60f
                }
                dz > 220f -> r.baseSpeed * (if (tierFactor >= 3) 0.94f else 0.87f) + bossBoost * 0.5f
                dz < -110f -> max(r.baseSpeed * 1.18f, speed * (0.98f + tierFactor * 0.024f)) + bossBoost
                else -> r.baseSpeed + bossBoost + (if (r.id % 2 == 0) 6f else -3f)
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
                    raceTakedowns++
                    totalTakedowns++
                    raceCash += bounty
                    nitroFuel = (nitroFuel + 0.34f).coerceAtMost(1f)
                    if (!s.calmMode) slowMoTimer = 0.56f
                    shakeAmp = 0.22f
                    sfx.playRashTakedown()
                    latestKillFeedEntry = "${op.callsign} WRECKED ${r.name} • TRAFFIC"
                    pushBanner(if (r.isBoss) "BOSS WRECKED!" else "TAKEDOWN!", "${r.name} +$$bounty", Color(0xFFFFB74D), 1.3f)
                    emitSparks(0.5f + (r.x - playerX) * 0.3f, 0.66f, 20, Color(0xFFFF9800))
                }
                continue
            }

            // Police siren pursuit & BUSTED meter
            var sirenPhase = r.sirenPhase
            if (r.isCop) {
                sirenPhase += rawDt * 9f
                if (rSameBranch && copHeat > 0.25f && abs(dz) < 16f && abs(newX - playerX) < 0.62f && speed < 155f) {
                    anyCopClose = true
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
                        val hitDmg = if (r.isCop) 14 else 10
                        hp = (hp - hitDmg).coerceAtLeast(0)
                        shakeAmp = max(shakeAmp, 0.10f)
                        sfx.playRashPunch()
                        emitSparks(0.5f, 0.72f, 10, Color(0xFFFFC107))
                        if (hp <= 0) {
                            crashTimer = 1.42f
                        }
                    }
                } else if (cd <= 0f && Random.nextFloat() < (if (r.isCop) 0.042f * curTrack.copAggressive.coerceAtLeast(0.6f) else 0.024f * curTrack.roadRageLevel)) {
                    telegraph = if (r.isCop) 0.60f else (0.68f / curTrack.roadRageLevel.coerceIn(0.75f, 1.25f))
                    cd = if (r.isCop) 2.1f else (3.2f / curTrack.roadRageLevel.coerceIn(0.75f, 1.35f))
                }
            } else {
                telegraph = 0f
            }

            // Gentle bike-to-bike rubbing sparks (only on same branch!)
            if (rSameBranch && crashTimer <= 0f && abs(dz) < 3.6f && abs(newX - playerX) < 0.30f) {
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

        // Update police heat & busted timer
        if (anyCopClose) {
            bustMeter = (bustMeter + rawDt * 0.24f).coerceAtMost(1f)
            sirenChirpTimer -= rawDt
            if (sirenChirpTimer <= 0f) {
                sirenChirpTimer = 0.9f
                sfx.playRashSiren()
            }
            if (bustMeter >= 1f) {
                finishFail("BUSTED", raceCash)
                return
            }
        } else {
            bustMeter = (bustMeter - rawDt * 0.22f).coerceAtLeast(0f)
            // Dynamic NFS 6 evasion: heat cools gently when breaking away cleanly above 105 mph, faster above 150 mph!
            val coolRate = (when {
                speed > 150f -> 0.085f
                speed > 105f -> 0.042f
                else -> 0.015f
            }) * op.evasionMult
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
            completeRace(raceTime, raceTakedowns, raceNearMisses, raceCash, totalTakedowns, topSpeedEver)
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

        // Drive live procedural motorcycle engine note
        val engineRpm = if (countdownTimer > 0f) (0.34f + (kotlin.math.sin(raceTime * 12f) * 0.12f)).coerceIn(0.22f, 0.55f) else rpm
        sfx.updateEngine(active = true, rpm = engineRpm, gear = gear, nitro = isNitro, inTunnel = effInTunnel, chopper = curHeatStars >= 2)

        updateFx(rawDt)

        _state.update {
            it.copy(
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
                isNitroActive = isNitro,
                isBraking = brakeHeld,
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
                sparks = simSparks.toList(),
                popups = simPopups.toList(),
                closestLeftRival = closestL,
                closestRightRival = closestR,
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
    }

    private fun emitPopup(text: String, sub: String, color: Color) {
        simPopups.add(RashPopup(nextFxId++, text, sub, color))
        if (simPopups.size > 4) simPopups.removeAt(0)
    }

    private fun pushBanner(title: String, sub: String, color: Color, sec: Float) {
        bannerTimer = sec
        _state.update {
            it.copy(eventBanner = title, eventBannerSub = sub, eventBannerColor = color)
        }
    }

    private fun spawnTraffic(playerZ: Float) {
        if (simTraffic.size > 7) return
        val spawnZ = playerZ + 430f + Random.nextFloat() * 90f
        // Never spawn an unavoidable traffic wall directly across a hazard!
        if (simHazards.any { hz -> abs(hz.z - spawnZ) < 38f && hz.kind in listOf(RoadHazardKind.LANDSLIDE, RoadHazardKind.BARRICADE, RoadHazardKind.ROADWORK_ZONE, RoadHazardKind.CATTLE) }) {
            return
        }
        val oncoming = Random.nextFloat() < 0.42f
        val isLht = curTrack.isLeftHandTraffic
        // LHT (India, Japan, UK, Australia, HK, etc.): drive LEFT (-x), oncoming approaches RIGHT (+x).
        // RHT (USA, Europe, Mainland China, S. America, etc.): drive RIGHT (+x), oncoming approaches LEFT (-x).
        val laneX = if (oncoming) {
            if (isLht) {
                if (Random.nextBoolean()) 0.24f else 0.64f
            } else {
                if (Random.nextBoolean()) -0.64f else -0.24f
            }
        } else {
            if (isLht) {
                if (Random.nextBoolean()) -0.64f else -0.24f
            } else {
                if (Random.nextBoolean()) 0.24f else 0.64f
            }
        }
        val spawnFork = simForks.firstOrNull { spawnZ >= (it.commitZ + 14f) && spawnZ <= (it.endZ - 24f) }
        val spawnBranch = if (spawnFork != null) {
            if (activeBranch != RouteBranch.MAIN && Random.nextFloat() < 0.72f) activeBranch
            else if (Random.nextBoolean()) RouteBranch.LEFT else RouteBranch.RIGHT
        } else {
            RouteBranch.MAIN
        }
        // Keep generous spacing from neighboring cars on the same branch so at least one clean lane is always open
        if (simTraffic.any { t -> t.branch == spawnBranch && abs(t.z - spawnZ) < 42f }) return
        val isUrbanTrack = curTrack.isUrban
        val kind = if (isUrbanTrack && Random.nextFloat() < 0.48f) {
            if (Random.nextBoolean()) TrafficKind.TAXI else TrafficKind.POLICE
        } else {
            TrafficKind.entries[Random.nextInt(TrafficKind.entries.size)]
        }
        val palette = listOf(
            Color(0xFFDDE3EB),
            Color(0xFFC43B3B),
            Color(0xFF2B6CB0),
            Color(0xFFE0A32E),
            Color(0xFF3E4C59),
            Color(0xFF2F855A)
        )
        val carColor = when (kind) {
            TrafficKind.TAXI -> Color(0xFFF7B71D) // NYC Taxi Yellow
            TrafficKind.POLICE -> Color(0xFF14171E) // Police Cruiser Jet Black
            else -> palette[Random.nextInt(palette.size)]
        }
        simTraffic.add(
            TrafficCar(
                id = nextTrafficId++,
                x = laneX,
                z = spawnZ,
                speed = if (oncoming) -(52f + Random.nextFloat() * 20f) else (48f + Random.nextFloat() * 22f),
                oncoming = oncoming,
                kind = kind,
                color = carColor,
                branch = spawnBranch
            )
        )
    }

    private fun completeRace(
        raceTime: Float,
        takedowns: Int,
        nearMisses: Int,
        combatCash: Int,
        totalTakedowns: Int,
        topSpeedEver: Int
    ) {
        val racersAhead = simRivals.count { !it.isCop && it.z > curTrack.lengthMeters }
        val place = (racersAhead + 1).coerceIn(1, curTrack.rivalCount + 1)
        val op = RashCatalog.operators.firstOrNull { it.id == _state.value.selectedOperatorId } ?: RashCatalog.operators.first()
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

        val prize = (basePrize * op.cashMult).toInt() + streakBonus + bossBonus
        val totalEarned = prize + combatCash + bountyBonus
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

        val updatedRecords = loadTrackRecords()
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
                    newBestTime = isNewBestTime && prevBestTime > 0f,
                    bossDefeated = bossDefeated,
                    dailyBountyBonus = bountyBonus
                )
            )
        }
        persistEconomy()
    }

    private fun finishFail(reason: String, combatCash: Int) {
        val kept = combatCash / 2
        val newCash = _state.value.cash + kept
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playRashCrash()
        _state.update {
            it.copy(
                cash = newCash,
                overlay = RashOverlay.RaceFail(
                    trackName = curTrack.name,
                    reason = reason,
                    progressPct = (it.progress * 100f).toInt().coerceIn(0, 99),
                    takedowns = it.raceTakedowns,
                    cashKept = kept
                )
            )
        }
        persistEconomy()
    }

    // --- Player Controls ---

    fun onSteerDrag(normalizedOffset: Float) {
        draggingSteer = true
        steerInput = normalizedOffset.coerceIn(-1f, 1f)
    }

    fun onSteerDirect(normalizedX: Float) {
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

        if (targetIdx >= 0) {
            val r = simRivals[targetIdx]
            val op = RashCatalog.operators.firstOrNull { it.id == s.selectedOperatorId } ?: RashCatalog.operators.first()
            val activeBike = RashCatalog.bikes.firstOrNull { it.id == s.playerBikeId } ?: RashCatalog.bikes.first()
            val dmg = ((if (isKick) 22 else weapon.damage) * op.meleeMult * (0.85f + activeBike.ramPower * 0.18f)).toInt()
            val knock = (if (isKick) 1.65f else weapon.knockback * 1.35f) * activeBike.ramPower
            val newHp = (r.hp - dmg).coerceAtLeast(0)
            val newVx = r.vx + side * knock
            // Newton's 3rd law recoil kickback against the player bike!
            lateralVel -= side * (if (isKick) 0.48f else 0.25f)
            val copAlert = if (r.isCop) 1.0f else min(1f, s.copHeat + curTrack.copAggressive * 0.38f)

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
                val totalBounty = bounty + comboBonus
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
                        nitroFuel = (it.nitroFuel + 0.34f).coerceAtMost(1f),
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

    fun startRace(trackIndex: Int = _state.value.selectedTrackIndex) {
        val safeIdx = trackIndex.coerceIn(0, RashCatalog.tracks.lastIndex)
        curTrack = RashCatalog.tracks[safeIdx]
        simSegments = RashCatalog.buildSegments(curTrack)
        simForks = RashCatalog.buildForks(curTrack)
        activeBranch = RouteBranch.MAIN
        activeForkIndex = -1
        lastForkCommittedIdx = -1
        shortcutsTaken = 0
        simRivals.clear()
        simTraffic.clear()
        simHazards.clear()
        simSparks.clear()
        simPopups.clear()
        finishFlag = false
        hitStopTimer = 0f
        bannerTimer = 1.4f
        steerInput = 0f
        draggingSteer = false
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

        val bike = RashCatalog.bikes.firstOrNull { it.id == _state.value.playerBikeId } ?: RashCatalog.bikes.first()
        val op = RashCatalog.operators.firstOrNull { it.id == _state.value.selectedOperatorId } ?: RashCatalog.operators.first()
        val maxHp = bike.baseArmor + _state.value.armorLevel * 22 + op.armorBonus

        // Spawn 7 competitive outlaw rivals tuned for earned Tier 3-5 fights + Regional Boss duels!
        val tier = curTrack.difficultyTier.coerceIn(1, 5)
        val isBossRace = RashCatalog.isBossTrack(safeIdx)
        val bossName = if (isBossRace) RashCatalog.bossNameFor(curTrack.worldRegion) else null
        val prevBestTime = prefs.getFloat("tr_time_$safeIdx", 0f)
        val gridSide = if (curTrack.isLeftHandTraffic) -1f else 1f
        for (i in 0 until curTrack.rivalCount) {
            val isBoss = isBossRace && i == curTrack.rivalCount - 1
            val lane = gridSide * (if (i % 2 == 0) 0.56f else 0.24f)
            val baseSpd = 128f + tier * 10.6f + i * 3.8f + (if (isBoss) 8f else 0f)
            val startZ = if (i == 0) 9f else if (i == 1) 14f else 18f + (i - 1) * 24f
            val rivalHp = (70 + tier * 13) + (if (isBoss) 55 else 0)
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

        // Generate authentic regional highway hazards across ALL 56 world circuits!
        var hzId = 1
        var hzZ = 130f
        val endZ = curTrack.lengthMeters - 150f
        while (hzZ < endZ) {
            val roll = Random.nextFloat()
            val hasWildlife = curTrack.traits.any {
                it.label.contains("WILDLIFE", true) || it.label.contains("SHEEP", true) || it.label.contains("CATTLE", true)
            }
            val hasSpeedTrap = curTrack.traits.any {
                it.label.contains("SPEED TRAP", true) || it.label.contains("NO LIMIT", true) || it.label.contains("SIGNALS", true)
            }
            val kind = when {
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
                hasWildlife && roll < 0.34f -> if (Random.nextBoolean()) RoadHazardKind.CATTLE else RoadHazardKind.DOG_PACK
                curTrack.worldRegion == "AFRICA" -> when {
                    curTrack.isUrban && roll < 0.30f -> RoadHazardKind.TRAFFIC_SIGNAL
                    curTrack.isUrban && roll < 0.56f -> RoadHazardKind.BARRICADE
                    curTrack.isDesert && roll < 0.34f -> RoadHazardKind.LANDSLIDE
                    roll < 0.30f -> RoadHazardKind.POTHOLE
                    roll < 0.56f -> RoadHazardKind.CATTLE
                    roll < 0.74f -> RoadHazardKind.DOG_PACK
                    roll < 0.88f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.STUNT_RAMP
                }
                curTrack.worldRegion == "S.AMER" -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.STUNT_RAMP
                    curTrack.biome.weather == RashWeather.SNOW && roll < 0.38f -> RoadHazardKind.LANDSLIDE
                    curTrack.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.32f -> RoadHazardKind.LANDSLIDE
                    roll < 0.58f -> RoadHazardKind.POTHOLE
                    roll < 0.76f -> RoadHazardKind.CATTLE
                    roll < 0.90f -> RoadHazardKind.SPEED_BREAKER
                    else -> RoadHazardKind.ROADWORK_ZONE
                }
                curTrack.worldRegion == "OCEANIA" -> when {
                    (hzId % 7 == 0) -> RoadHazardKind.STUNT_RAMP
                    curTrack.country in setOf("VIETNAM", "THAILAND", "INDONESIA") && roll < 0.28f -> RoadHazardKind.DOG_PACK
                    curTrack.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.30f -> RoadHazardKind.POTHOLE
                    roll < 0.56f -> RoadHazardKind.LANDSLIDE
                    roll < 0.76f -> RoadHazardKind.ROADWORK_ZONE
                    roll < 0.90f -> RoadHazardKind.PEDESTRIAN
                    else -> RoadHazardKind.BARRICADE
                }
                curTrack.biome.weather == RashWeather.SNOW -> when {
                    (hzId % 8 == 0) -> RoadHazardKind.STUNT_RAMP
                    roll < 0.32f -> RoadHazardKind.LANDSLIDE
                    roll < 0.56f -> RoadHazardKind.POTHOLE
                    roll < 0.74f -> RoadHazardKind.OIL_SLICK
                    roll < 0.88f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.CATTLE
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
                    roll < 0.74f -> RoadHazardKind.CATTLE
                    roll < 0.88f -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.SPEED_BREAKER
                }
                curTrack.biome.wetAsphalt -> when {
                    (hzId % 6 == 0) -> RoadHazardKind.BARRICADE
                    roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
                    roll < 0.56f -> RoadHazardKind.OIL_SLICK
                    roll < 0.76f -> RoadHazardKind.POTHOLE
                    roll < 0.90f -> RoadHazardKind.ROADWORK_ZONE
                    else -> RoadHazardKind.DOG_PACK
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
            }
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
                simHazards.add(
                    RoadHazard(
                        id = hzId++,
                        kind = hKind,
                        x = hLaneX,
                        z = hzZ,
                        vx = hVx,
                        signalPhase = if (hKind == RoadHazardKind.TRAFFIC_SIGNAL) 1.0f else Random.nextFloat() * 9.5f,
                        branch = branch
                    )
                )
            }

            fun archHazard(arch: BranchArchetype): RoadHazardKind = when (arch) {
                BranchArchetype.DIRT_SHORTCUT -> when (hzId % 4) {
                    0 -> RoadHazardKind.STUNT_RAMP
                    1 -> RoadHazardKind.POTHOLE
                    2 -> RoadHazardKind.CATTLE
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
            }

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
                nitroFuel = 1f,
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
                copHeat = 0f,
                bustMeter = 0f,
                sirenActive = false,
                shakeAmp = 0f,
                flashAlpha = 0f,
                skyOffset = 0f,
                comboCount = 0,
                comboTimer = 0f,
                eventBanner = if (isBossRace) "BOSS DUEL" else "GET READY",
                eventBannerSub = if (isBossRace && bossName != null) "$bossName • ${curTrack.drivingSideInstruction}" else "${curTrack.name} • ${curTrack.drivingSideInstruction}",
                eventBannerColor = if (isBossRace) Color(0xFFFFD166) else curTrack.accent,
                pbTimeSec = prevBestTime,
                pbDeltaSec = null,
                isBossRace = isBossRace,
                bossName = bossName,
                rivals = simRivals.toList(),
                traffic = emptyList(),
                hazards = simHazards.toList(),
                sparks = emptyList(),
                popups = emptyList(),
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
                killFeed = emptyList()
            )
        }
    }

    fun openTracks() {
        sfx.playDetentTick()
        _state.update { it.copy(screen = RashScreen.TRACKS, overlay = RashOverlay.None) }
    }

    fun openGarage() {
        sfx.playDetentTick()
        _state.update { it.copy(screen = RashScreen.GARAGE, overlay = RashOverlay.None) }
    }

    fun goHome() {
        sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
        sfx.playDetentTick()
        nitroHeld = false
        brakeHeld = false
        draggingSteer = false
        _state.update { it.copy(screen = RashScreen.HOME, overlay = RashOverlay.None) }
    }

    fun togglePause() {
        sfx.playDetentTick()
        nitroHeld = false
        brakeHeld = false
        _state.update {
            when (it.overlay) {
                RashOverlay.None -> {
                    sfx.updateEngine(active = false, rpm = 0.2f, gear = 1, nitro = false, inTunnel = false)
                    it.copy(overlay = RashOverlay.Paused)
                }
                RashOverlay.Paused -> it.copy(overlay = RashOverlay.None)
                else -> it
            }
        }
    }

    fun openSettings() {
        sfx.playDetentTick()
        _state.update { it.copy(overlay = RashOverlay.Settings) }
    }

    fun closeOverlay() {
        sfx.playDetentTick()
        _state.update { it.copy(overlay = RashOverlay.None) }
    }

    fun selectOrBuyBike(bikeId: Int) {
        val bike = RashCatalog.bikes.firstOrNull { it.id == bikeId } ?: return
        val s = _state.value
        if (bikeId in s.ownedBikeIds) {
            sfx.playDetentTick()
            _state.update { it.copy(playerBikeId = bikeId) }
            persistEconomy()
        } else if (s.cash >= bike.price) {
            sfx.playRashTakedown()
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
        val op = RashCatalog.operators.firstOrNull { it.id == operatorId } ?: return
        val s = _state.value
        if (operatorId in s.ownedOperatorIds) {
            sfx.playDetentTick()
            _state.update { it.copy(selectedOperatorId = operatorId) }
            persistEconomy()
        } else if (s.cash >= op.price) {
            sfx.playRashTakedown()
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
    }

    fun toggleHaptics() {
        val next = !_state.value.hapticsEnabled
        sfx.hapticsEnabled = next
        prefs.edit().putBoolean("haptics", next).apply()
        _state.update { it.copy(hapticsEnabled = next) }
    }

    fun toggleCalmMode() {
        val next = !_state.value.calmMode
        sfx.playDetentTick()
        prefs.edit().putBoolean("calm_mode", next).apply()
        _state.update { it.copy(calmMode = next) }
    }

    fun setSfxVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.sfxVolume = clamped
        prefs.edit().putFloat("sfx_volume", clamped).apply()
        _state.update { it.copy(sfxVolume = clamped) }
    }

    fun setHapticIntensity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sfx.hapticIntensity = clamped
        prefs.edit().putFloat("haptic_intensity", clamped).apply()
        _state.update { it.copy(hapticIntensity = clamped) }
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

    internal fun pauseLoopForTest() {
        loopJob?.cancel()
        loopJob = null
    }

    internal fun stepSimulationForTest(dt: Float) {
        stepFrame(dt.coerceIn(0.006f, 0.032f))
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

    override fun onCleared() {
        super.onCleared()
        loopJob?.cancel()
        sfx.release()
    }
}
