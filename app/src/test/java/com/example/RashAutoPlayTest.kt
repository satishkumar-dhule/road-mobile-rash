package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.rash.RashCameraView
import com.example.rash.RashCatalog
import com.example.rash.RashOverlay
import com.example.rash.RashUiState
import com.example.rash.RashViewModel
import com.example.rash.RoadHazardKind
import com.example.ui.rash.gl.RashGlSafety
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100-Cycle Ralph Observe-Fix-Validate Autoplay & GL Visual-Safety Harness.
 * Runs 100 sequential Ralph verification cycles (10 races/cycle = 1,000 full races)
 * across all 6 tracks, 4 bot profiles, 4 camera views (CHASE, LOW, HELMET, AERIAL),
 * and 30-60 FPS frame deltas, auditing BOTH gameplay simulation invariants and
 * production RashGlSafety projection invariants every frame.
 * Writes the complete 100-cycle log to build/reports/ralph_loop_100_report.txt.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashAutoPlayTest {

    private enum class BotProfile { SMART_RACER, BRAWLER, ERRATIC_HUMAN, CURVE_STRESS }

    @Test
    fun run100CycleRalphLoopAndValidateAllLayers() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        if (vm.state.value.soundEnabled) vm.toggleSound()
        if (vm.state.value.hapticsEnabled) vm.toggleHaptics()

        val ralphCycles = 100
        val racesPerCycle = 10
        val reportLines = mutableListOf<String>()
        val cycleSummaries = mutableListOf<String>()

        var totalFrames = 0L
        var finishedRaces = 0
        var wreckedRaces = 0
        var timeoutRaces = 0
        var nanOrInfCount = 0
        var outOfBoundsCount = 0
        var impossibleSpeedCount = 0
        var xTeleportCount = 0
        var leanSnapCount = 0
        var wobbleOscillationEvents = 0
        var stuckSpeedEvents = 0

        // Strict zero-flash & GL near-plane safety counters
        var nonZeroFlashAlphaFrames = 0L
        var nonZeroLightningFrames = 0L
        var nearPlaneSpriteViolations = 0L
        var nearPlaneGlowViolations = 0L
        var nearPlaneHeadlightClipViolations = 0L
        var runawayCoverageViolations = 0L
        var beaconClampViolations = 0L
        var maxFlashAlpha = 0f
        var maxLightningAlpha = 0f
        var maxVisibleScreenCoverage = 0f
        var minHeadlightEdgeClearanceM = Float.MAX_VALUE

        var maxAbsPlayerX = 0f
        var maxAbsLean = 0f
        var maxSpeedMph = 0f
        var attackStuckEvents = 0
        var totalKicks = 0
        var totalStrikes = 0
        var totalTakedowns = 0
        var totalNearMisses = 0
        var totalCrashes = 0
        var invulnViolationCrashes = 0
        var impossibleTrafficWalls = 0
        var heat1Count = 0
        var heat2Count = 0
        var heat3Count = 0
        var radioEvents = 0
        var evasionEvents = 0
        var chopperActiveFrames = 0L
        var sharpCurveWarnFrames = 0L
        var railScrapeFrames = 0L
        var earlyWreckCount = 0
        var minCrashGapSec = Float.MAX_VALUE
        var totalFinishPlaceSum = 0L
        var zeroLeanReleaseLagCount = 0

        val anomalySamples = mutableListOf<String>()
        fun recordAnomaly(msg: String) {
            if (anomalySamples.size < 50) anomalySamples.add(msg)
        }

        val trackStats = Array(RashCatalog.tracks.size) { IntArray(4) } // finish, wreck, takedowns, crashes
        val cameras = RashCameraView.entries

        for (cycle in 1..ralphCycles) {
            var cycleFrames = 0L
            var cycleFinishes = 0
            var cycleWrecks = 0
            var cycleAnomalies = 0

            for (r in 0 until racesPerCycle) {
                val iter = (cycle - 1) * racesPerCycle + r
                val rng = Random(2026L + iter * 7919L)
                val trackIdx = iter % RashCatalog.tracks.size
                val profile = BotProfile.entries[iter % BotProfile.entries.size]
                val camView = cameras[(cycle + r) % cameras.size]
                val eyeZ = when (camView) {
                    RashCameraView.CHASE -> -3.85f
                    RashCameraView.LOW -> -2.75f
                    RashCameraView.HELMET -> -0.50f
                    RashCameraView.AERIAL -> -6.80f
                }
                val dt = when (iter % 3) {
                    0 -> 0.016f
                    1 -> 0.022f
                    else -> 0.030f
                }

                vm.startRace(trackIdx)
                val maxSimSec = 85f
                val maxFrames = (maxSimSec / dt).toInt()

                var prevX = 0f
                var prevLean = 0f
                var prevCrashTimer = 0f
                var prevAttackAnim = 0f
                var lastCrashTime = -10f
                var prevRadio: String? = null
                var prevHeat = 0
                var stuckTime = 0f
                var attackFrozenTime = 0f
                var idleSteerTime = 0f
                var idleLeanSignFlips = 0
                var prevIdleLeanSign = 0
                var iterCrashes = 0
                var wallCheckedZ = -100f

                for (f in 0 until maxFrames) {
                    val s = vm.state.value
                    if (s.overlay != RashOverlay.None) break

                    val activeSteer = chooseBotInputs(vm, s, profile, rng, f)
                    if (activeSteer.kicked) totalKicks++
                    if (activeSteer.struck) totalStrikes++

                    vm.stepSimulationForTest(dt)
                    totalFrames++
                    cycleFrames++

                    val n = vm.state.value

                    // 1. Finite numeric integrity
                    if (!n.playerX.isFinite() || !n.playerY.isFinite() || !n.playerZ.isFinite() ||
                        !n.playerSpeed.isFinite() || !n.playerLean.isFinite() || !n.rpm.isFinite() ||
                        !n.flashAlpha.isFinite() || !n.lightningFlash.isFinite() || !n.shakeAmp.isFinite()
                    ) {
                        nanOrInfCount++
                        cycleAnomalies++
                        recordAnomaly("cycle=$cycle iter=$iter t=${fmt(n.raceTimeSec)} tr=$trackIdx NaN/Inf detected")
                        break
                    }

                    // 2. Bounds & speed invariants
                    maxAbsPlayerX = max(maxAbsPlayerX, abs(n.playerX))
                    maxAbsLean = max(maxAbsLean, abs(n.playerLean))
                    maxSpeedMph = max(maxSpeedMph, n.playerSpeed)
                    if (abs(n.playerX) > 1.20f) {
                        outOfBoundsCount++
                        cycleAnomalies++
                        recordAnomaly("cycle=$cycle iter=$iter tr=$trackIdx OOB playerX=${fmt(n.playerX)}")
                    }
                    if (n.playerSpeed < -0.1f || n.playerSpeed > 400f) {
                        impossibleSpeedCount++
                        cycleAnomalies++
                        recordAnomaly("cycle=$cycle iter=$iter tr=$trackIdx speed=${fmt(n.playerSpeed)}")
                    }

                    // 3. Teleport / snap checks (skip during crash recovery)
                    if (f > 2 && n.crashTimer <= 0f && prevCrashTimer <= 0f) {
                        val dx = abs(n.playerX - prevX)
                        val dl = abs(n.playerLean - prevLean)
                        if (dx > 0.22f) {
                            xTeleportCount++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter tr=$trackIdx X snap dx=${fmt(dx)}")
                        }
                        if (dl > 0.55f) {
                            leanSnapCount++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter tr=$trackIdx Lean snap dl=${fmt(dl)}")
                        }
                    }

                    // 4. STRICT zero screen-flash & lightning invariants
                    if (n.flashAlpha > maxFlashAlpha) maxFlashAlpha = n.flashAlpha
                    if (n.lightningFlash > maxLightningAlpha) maxLightningAlpha = n.lightningFlash
                    if (n.flashAlpha > 0.001f) {
                        nonZeroFlashAlphaFrames++
                        cycleAnomalies++
                        recordAnomaly("cycle=$cycle iter=$iter flashAlpha=${fmt(n.flashAlpha)} > 0")
                    }
                    if (n.lightningFlash > 0.001f) {
                        nonZeroLightningFrames++
                        cycleAnomalies++
                        recordAnomaly("cycle=$cycle iter=$iter lightningFlash=${fmt(n.lightningFlash)} > 0")
                    }

                    // 5. Production RashGlSafety OpenGL projection & near-plane clip audit
                    // Verify ALL traffic cars, rivals, and crash sparks obey safe camera bounds!
                    for (car in n.traffic) {
                        val dz = car.z - n.playerZ
                        if (dz !in -10f..40f) continue
                        val sa = RashGlSafety.spriteCamAlpha(dz, eyeZ)
                        val ga = RashGlSafety.glowCamAlpha(dz, eyeZ, 0.68f)
                        val ha = RashGlSafety.headlightDecalAlpha(dz, eyeZ, 0.34f)
                        if (dz - eyeZ <= RashGlSafety.MIN_SPRITE_CAM_DIST_M && sa > 0f) {
                            nearPlaneSpriteViolations++
                            cycleAnomalies++
                        }
                        if (dz - eyeZ <= RashGlSafety.MIN_GLOW_CAM_DIST_M && ga > 0f) {
                            nearPlaneGlowViolations++
                            cycleAnomalies++
                        }
                        if (ha > 0.001f) {
                            // Trailing edge of oncoming headlight decal is at dz - 6.0f
                            val edgeClearance = (dz - 6.0f) - eyeZ
                            if (edgeClearance < minHeadlightEdgeClearanceM) minHeadlightEdgeClearanceM = edgeClearance
                            if (edgeClearance <= RashGlSafety.NEAR_CLIP_M * 1.5f) {
                                nearPlaneHeadlightClipViolations++
                                cycleAnomalies++
                                recordAnomaly("cycle=$cycle cam=$camView headlight decal edge=${fmt(edgeClearance)}m")
                            }
                        }
                        if (sa > 0.01f) {
                            val cov = RashGlSafety.estimatedScreenWidthCoverage(2.48f, dz, eyeZ, 0.72f)
                            if (cov > maxVisibleScreenCoverage) maxVisibleScreenCoverage = cov
                            if (cov > 1.75f) {
                                runawayCoverageViolations++
                                cycleAnomalies++
                                recordAnomaly("cycle=$cycle cam=$camView runaway sprite coverage=${fmt(cov)} camDist=${fmt(dz - eyeZ)}")
                            }
                        }
                    }
                    for (riv in n.rivals) {
                        val dz = riv.z - n.playerZ
                        if (dz !in -10f..40f) continue
                        val ga = RashGlSafety.glowCamAlpha(dz, eyeZ, 0.58f)
                        if (dz - eyeZ <= RashGlSafety.MIN_GLOW_CAM_DIST_M && ga > 0f) {
                            nearPlaneGlowViolations++
                            cycleAnomalies++
                        }
                        val bw = RashGlSafety.smoothBeaconWeight(sin(riv.sirenPhase))
                        if (bw < 0.21f || bw > 1.01f) beaconClampViolations++
                    }

                    // 6. Idle wobble / self-centering detector
                    val steeringReleased = !activeSteer.usedButton && !activeSteer.usedDrag
                    if (steeringReleased && n.crashTimer <= 0f && n.countdownTimer <= 0f && !n.offRoad) {
                        idleSteerTime += dt
                        val sign = if (n.playerLean > 0.04f) 1 else if (n.playerLean < -0.04f) -1 else 0
                        if (sign != 0 && prevIdleLeanSign != 0 && sign != prevIdleLeanSign) {
                            idleLeanSignFlips++
                        }
                        if (sign != 0) prevIdleLeanSign = sign
                        if (idleSteerTime >= 0.9f) {
                            if (idleLeanSignFlips >= 4) {
                                wobbleOscillationEvents++
                                cycleAnomalies++
                                recordAnomaly("cycle=$cycle iter=$iter idle wobble flips=$idleLeanSignFlips")
                            }
                            if (abs(n.playerLean) > 0.22f && abs(n.roadSlope) < 0.2f) {
                                zeroLeanReleaseLagCount++
                            }
                            idleSteerTime = 0f
                            idleLeanSignFlips = 0
                        }
                    } else {
                        idleSteerTime = 0f
                        idleLeanSignFlips = 0
                        prevIdleLeanSign = 0
                    }

                    // 7. Stuck speed detector
                    if (n.countdownTimer <= 0f && n.crashTimer <= 0f && !n.isBraking && n.playerSpeed < 15f) {
                        stuckTime += dt
                        if (stuckTime > 2.0f) {
                            stuckSpeedEvents++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter stuck speed=${fmt(n.playerSpeed)}")
                            stuckTime = 0f
                        }
                    } else {
                        stuckTime = 0f
                    }

                    // 8. Frozen attack animation detector
                    val attackedThisFrame = activeSteer.kicked || activeSteer.struck
                    if (!attackedThisFrame && n.attackAnim > 0.01f && n.attackAnim >= prevAttackAnim - 0.0005f) {
                        attackFrozenTime += dt
                        if (attackFrozenTime > 0.25f) {
                            attackStuckEvents++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter attackAnim frozen=${fmt(n.attackAnim)}")
                            attackFrozenTime = 0f
                        }
                    } else {
                        attackFrozenTime = 0f
                    }
                    prevAttackAnim = n.attackAnim

                    // 9. Crash & invulnerability check
                    if (n.crashTimer > 0.1f && prevCrashTimer <= 0.01f) {
                        totalCrashes++
                        iterCrashes++
                        val gap = n.raceTimeSec - lastCrashTime
                        if (lastCrashTime > 0f && gap < minCrashGapSec) minCrashGapSec = gap
                        if (lastCrashTime > 0f && gap < 1.1f && n.playerHp > 0) {
                            invulnViolationCrashes++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter double crash gap=${fmt(gap)}s")
                        }
                        lastCrashTime = n.raceTimeSec
                    }

                    // 10. Impossible 4-lane traffic wall detector
                    if (n.playerZ - wallCheckedZ > 15f) {
                        wallCheckedZ = n.playerZ
                        var b0 = false; var b1 = false; var b2 = false; var b3 = false
                        for (car in n.traffic) {
                            val dz = car.z - n.playerZ
                            if (dz in 12f..34f) {
                                when {
                                    car.x < -0.5f -> b0 = true
                                    car.x < 0.0f -> b1 = true
                                    car.x < 0.5f -> b2 = true
                                    else -> b3 = true
                                }
                            }
                        }
                        if (b0 && b1 && b2 && b3) {
                            impossibleTrafficWalls++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter ALL 4 LANES BLOCKED at z=${fmt(n.playerZ)}")
                        }
                    }

                    // 11. NFS 6 pursuit & telemetry counters
                    if (n.heatStars > prevHeat) {
                        when (n.heatStars) {
                            1 -> heat1Count++
                            2 -> heat2Count++
                            3 -> heat3Count++
                        }
                    }
                    if (n.radioCallout != null && n.radioCallout != prevRadio) {
                        radioEvents++
                        if (n.radioCallout.contains("EVADED", ignoreCase = true)) evasionEvents++
                    }
                    if (n.heatStars >= 2 && !n.inTunnel) chopperActiveFrames++
                    if (abs(n.sharpCurveAhead) > 0.2f) sharpCurveWarnFrames++
                    if (n.isScrapingRail) railScrapeFrames++

                    prevX = n.playerX
                    prevLean = n.playerLean
                    prevCrashTimer = n.crashTimer
                    prevRadio = n.radioCallout
                    prevHeat = n.heatStars
                }

                val end = vm.state.value
                totalTakedowns += end.raceTakedowns
                totalNearMisses += end.raceNearMisses
                trackStats[trackIdx][2] += end.raceTakedowns
                trackStats[trackIdx][3] += iterCrashes

                when (val ov = end.overlay) {
                    is RashOverlay.RaceFinish -> {
                        finishedRaces++
                        cycleFinishes++
                        totalFinishPlaceSum += ov.place
                        trackStats[trackIdx][0]++
                    }
                    is RashOverlay.RaceFail -> {
                        wreckedRaces++
                        cycleWrecks++
                        if (end.raceTimeSec < 5f) {
                            earlyWreckCount++
                            cycleAnomalies++
                            recordAnomaly("cycle=$cycle iter=$iter early wreck t=${fmt(end.raceTimeSec)}s")
                        }
                        trackStats[trackIdx][1]++
                    }
                    else -> timeoutRaces++
                }
            }

            cycleSummaries.add("Cycle ${cycle.toString().padStart(3, '0')}: races=$racesPerCycle frames=$cycleFrames fin=$cycleFinishes wreck=$cycleWrecks anomalies=$cycleAnomalies")
        }

        val avgPlace = if (finishedRaces > 0) totalFinishPlaceSum.toDouble() / finishedRaces else 0.0

        reportLines.add("=== APEX RASH 100-CYCLE RALPH LOOP & GL SAFETY REPORT ===")
        reportLines.add("Ralph Cycles: $ralphCycles x $racesPerCycle races/cycle = ${ralphCycles * racesPerCycle} races | Total Frames: $totalFrames")
        reportLines.add("Cameras Audited: CHASE, LOW, HELMET, AERIAL | Profiles: SMART_RACER, BRAWLER, ERRATIC_HUMAN, CURVE_STRESS")
        reportLines.add("Outcomes: finished=$finishedRaces | wrecked=$wreckedRaces | earlyWrecks(<5s)=$earlyWreckCount | timeout=$timeoutRaces | avgPlace=${String.format(Locale.US, "%.2f", avgPlace)}")
        reportLines.add("--- ZERO-FLASH & GL NEAR-PLANE AUDIT ---")
        reportLines.add("nonZeroFlashAlphaFrames=$nonZeroFlashAlphaFrames (max=${fmt(maxFlashAlpha)}) | nonZeroLightningFrames=$nonZeroLightningFrames (max=${fmt(maxLightningAlpha)})")
        reportLines.add("nearPlaneSpriteViolations=$nearPlaneSpriteViolations | nearPlaneGlowViolations=$nearPlaneGlowViolations | nearPlaneHeadlightClipViolations=$nearPlaneHeadlightClipViolations")
        reportLines.add("runawayCoverageViolations=$runawayCoverageViolations (maxCov=${fmt(maxVisibleScreenCoverage)}x) | minHeadlightEdgeClearance=${if (minHeadlightEdgeClearanceM < 999f) fmt(minHeadlightEdgeClearanceM) else "n/a"}m | beaconClampViolations=$beaconClampViolations")
        reportLines.add("--- PHYSICS & CONTROLS ---")
        reportLines.add("NaN/Inf=$nanOrInfCount | OOB(|x|>1.20)=$outOfBoundsCount | badSpeed=$impossibleSpeedCount | xTeleports=$xTeleportCount | leanSnaps=$leanSnapCount")
        reportLines.add("wobbleEvents=$wobbleOscillationEvents | idleLeanLag=$zeroLeanReleaseLagCount | stuckSpeed=$stuckSpeedEvents | attackStuck=$attackStuckEvents")
        reportLines.add("maxAbsX=${fmt(maxAbsPlayerX)} | maxAbsLean=${fmt(maxAbsLean)} | maxSpeed=${fmt(maxSpeedMph)} mph | railScrapeFrames=$railScrapeFrames")
        reportLines.add("--- COMBAT, FAIRNESS & NFS 6 PURSUIT ---")
        reportLines.add("kicks=$totalKicks | strikes=$totalStrikes | takedowns=$totalTakedowns | nearMisses=$totalNearMisses | crashes=$totalCrashes | minCrashGap=${if (minCrashGapSec < 999f) fmt(minCrashGapSec) else "n/a"}s")
        reportLines.add("invulnViolations=$invulnViolationCrashes | impossible4LaneWalls=$impossibleTrafficWalls")
        reportLines.add("heatEscalations: 1★=$heat1Count 2★=$heat2Count 3★=$heat3Count | radioCallouts=$radioEvents | evasions=$evasionEvents")
        reportLines.add("chopperActiveFrames=$chopperActiveFrames | sharpCurveWarnFrames=$sharpCurveWarnFrames")
        reportLines.add("--- PER-TRACK BREAKDOWN ---")
        for (i in RashCatalog.tracks.indices) {
            val st = trackStats[i]
            reportLines.add("Track $i (${RashCatalog.tracks[i].name}): fin=${st[0]} wreck=${st[1]} td=${st[2]} crash=${st[3]}")
        }
        reportLines.add("--- 100 RALPH CYCLES LOG ---")
        cycleSummaries.forEach { reportLines.add(it) }
        reportLines.add("--- SAMPLE ANOMALIES (${anomalySamples.size} captured) ---")
        anomalySamples.forEach { reportLines.add("  * $it") }

        val fullReport = reportLines.joinToString("\n")
        println(reportLines.take(24).joinToString("\n"))

        val outFile = File("build/reports/ralph_loop_100_report.txt")
        outFile.parentFile?.mkdirs()
        outFile.writeText(fullReport)

        assertTrue("Expected zero NaN/Inf across 100 Ralph cycles, got $nanOrInfCount", nanOrInfCount == 0)
        assertTrue("Expected zero OOB |x|>1.13, got $outOfBoundsCount (maxAbsX=$maxAbsPlayerX)", outOfBoundsCount == 0 && maxAbsPlayerX <= 1.13f)
        assertTrue("Expected zero impossible speeds, got $impossibleSpeedCount", impossibleSpeedCount == 0)
        assertTrue("Expected zero stuck attack animations, got $attackStuckEvents", attackStuckEvents == 0)
        assertTrue("Expected strictly 0 flashAlpha frames, got $nonZeroFlashAlphaFrames (max=$maxFlashAlpha)", nonZeroFlashAlphaFrames == 0L)
        assertTrue("Expected strictly 0 lightningFlash frames, got $nonZeroLightningFrames (max=$maxLightningAlpha)", nonZeroLightningFrames == 0L)
        assertTrue("Expected zero near-plane sprite clip violations, got $nearPlaneSpriteViolations", nearPlaneSpriteViolations == 0L)
        assertTrue("Expected zero near-plane glow clip violations, got $nearPlaneGlowViolations", nearPlaneGlowViolations == 0L)
        assertTrue("Expected zero near-plane headlight decal clip violations, got $nearPlaneHeadlightClipViolations", nearPlaneHeadlightClipViolations == 0L)
        assertTrue("Expected zero runaway screen coverage >1.75x, got $runawayCoverageViolations (max=$maxVisibleScreenCoverage)", runawayCoverageViolations == 0L)
        assertTrue("Expected zero invuln double-crash violations, got $invulnViolationCrashes", invulnViolationCrashes == 0)
        assertTrue("Expected zero impossible 4-lane walls, got $impossibleTrafficWalls", impossibleTrafficWalls == 0)
        assertTrue("Expected zero wobble oscillation events, got $wobbleOscillationEvents", wobbleOscillationEvents == 0)
    }

    private data class BotStep(
        val usedButton: Boolean = false,
        val usedDrag: Boolean = false,
        val kicked: Boolean = false,
        val struck: Boolean = false
    )

    private fun chooseBotInputs(
        vm: RashViewModel,
        s: RashUiState,
        profile: BotProfile,
        rng: Random,
        frame: Int
    ): BotStep {
        var usedBtn = false
        var usedDrag = false
        var kicked = false
        var struck = false

        when (profile) {
            BotProfile.SMART_RACER -> {
                val targetX = findSafestLaneX(s)
                val err = targetX - s.playerX
                if (abs(err) > 0.08f) {
                    vm.setSteerButton(0f)
                    vm.onSteerDrag((err * 2.1f).coerceIn(-1f, 1f))
                    usedDrag = true
                } else {
                    vm.onSteerRelease()
                    vm.setSteerButton(0f)
                }
                val redSignalAhead = s.upcomingHazardLabel == "RED SIGNAL" && s.upcomingHazardDistM < 65
                vm.setBrake(redSignalAhead)
                vm.setNitro(!redSignalAhead && abs(s.sharpCurveAhead) < 0.65f && s.nitroFuel > 0.35f)
                if ((s.canStrikeLeft || s.canStrikeRight) && frame % 12 == 0) {
                    if (rng.nextBoolean()) {
                        vm.performKick(); kicked = true
                    } else {
                        vm.performStrike(); struck = true
                    }
                }
            }
            BotProfile.BRAWLER -> {
                val rival = s.closestRightRival ?: s.closestLeftRival
                if (rival != null) {
                    val sideOffset = if (rival.x >= s.playerX) rival.x - 0.30f else rival.x + 0.30f
                    val err = sideOffset - s.playerX
                    vm.setSteerButton(if (abs(err) > 0.06f) (if (err > 0f) 1f else -1f) else 0f)
                    usedBtn = abs(err) > 0.06f
                    vm.onSteerRelease()
                    if (frame % 9 == 0) {
                        if (frame % 18 == 0) { vm.performKick(); kicked = true }
                        else { vm.performStrike(); struck = true }
                    }
                } else {
                    val tx = findSafestLaneX(s)
                    val err = tx - s.playerX
                    if (abs(err) > 0.1f) {
                        vm.setSteerButton(if (err > 0f) 1f else -1f)
                        usedBtn = true
                    } else vm.setSteerButton(0f)
                    vm.onSteerRelease()
                }
                vm.setBrake(false)
                vm.setNitro(s.nitroFuel > 0.5f && frame % 120 < 45)
            }
            BotProfile.ERRATIC_HUMAN -> {
                when ((frame / 18) % 5) {
                    0 -> { vm.setSteerButton(-1f); vm.onSteerRelease(); usedBtn = true }
                    1 -> { vm.setSteerButton(1f); vm.onSteerRelease(); usedBtn = true }
                    2 -> { vm.setSteerButton(0f); vm.onSteerRelease() }
                    3 -> { vm.setSteerButton(0f); vm.onSteerDrag((rng.nextFloat() * 2f - 1f)); usedDrag = true }
                    else -> { vm.setSteerButton(0f); vm.onSteerRelease() }
                }
                vm.setBrake(frame % 95 in 0..8)
                vm.setNitro(frame % 75 in 0..25)
                if (frame % 16 == 0) { vm.performKick(); kicked = true }
                if (frame % 23 == 0) { vm.performStrike(); struck = true }
            }
            BotProfile.CURVE_STRESS -> {
                val holdDir = if ((frame / 90) % 2 == 0) 1f else -1f
                vm.setSteerButton(holdDir)
                usedBtn = true
                vm.onSteerRelease()
                vm.setBrake(false)
                vm.setNitro(s.nitroFuel > 0.25f)
            }
        }
        return BotStep(usedBtn, usedDrag, kicked, struck)
    }

    private fun findSafestLaneX(s: RashUiState): Float {
        val lanes = floatArrayOf(-0.75f, -0.25f, 0.25f, 0.75f)
        var bestLane = s.playerX.coerceIn(-0.75f, 0.75f)
        var bestCost = Float.MAX_VALUE
        for (lane in lanes) {
            var cost = abs(lane - s.playerX) * 0.25f
            for (car in s.traffic) {
                val dz = car.z - s.playerZ
                if (dz in -2f..95f) {
                    val dx = abs(car.x - lane)
                    if (dx < 0.34f) {
                        val urgency = 100f / dz.coerceAtLeast(8f)
                        cost += urgency * (if (car.oncoming) 2.2f else 1.3f)
                    }
                }
            }
            for (hz in s.hazards) {
                val dz = hz.z - s.playerZ
                if (!hz.triggered && dz in 0f..80f && hz.kind != RoadHazardKind.STUNT_RAMP) {
                    if (abs(hz.x - lane) < 0.34f) cost += 60f / dz.coerceAtLeast(8f)
                }
            }
            if (cost < bestCost) {
                bestCost = cost
                bestLane = lane
            }
        }
        return bestLane
    }

    private fun fmt(v: Float): String = String.format(Locale.US, "%.3f", v)
}
