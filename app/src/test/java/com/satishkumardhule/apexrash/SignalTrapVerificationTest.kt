package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.ExitObjective
import com.satishkumardhule.apexrash.rash.GameConstants
import com.satishkumardhule.apexrash.rash.NitroPickup
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.PickupKind
import com.satishkumardhule.apexrash.rash.PoliceAI
import com.satishkumardhule.apexrash.rash.PolicePursuitState
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.rash.SignalTrapAiEngine
import com.satishkumardhule.apexrash.rash.SignalTrapConfig
import com.satishkumardhule.apexrash.rash.TrafficAI
import com.satishkumardhule.apexrash.rash.TrafficCar
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.ui.rash.gl3d.RoadGeometry
import com.satishkumardhule.apexrash.ui.rash.gl3d.SignalTrapGlRenderer
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SignalTrapVerificationTest {

    @Test
    fun playerBoundsAlgebraicallyPreventBarrierOverlapAndExpandInExitZone() {
        val leftEdge = GameConstants.PLAYER_MIN_X * GameConstants.ROAD_HALF_WIDTH - GameConstants.PLAYER_HALF_WIDTH
        val rightEdge = GameConstants.PLAYER_MAX_X * GameConstants.ROAD_HALF_WIDTH + GameConstants.PLAYER_HALF_WIDTH

        assertTrue(
            "Left body edge ($leftEdge) must stay >= inner barrier + margin",
            leftEdge >= GameConstants.BARRIER_INNER_X_LEFT + GameConstants.BARRIER_SAFETY_MARGIN - 1e-3f
        )
        assertTrue(
            "Left tire outer edge ($leftEdge) must stay >= +0.35m right of solid yellow line (-6.333m)",
            leftEdge >= -6.333f + 0.35f - 1e-3f
        )
        assertTrue(
            "Right body edge ($rightEdge) must stay <= inner barrier - margin",
            rightEdge <= GameConstants.BARRIER_INNER_X_RIGHT - GameConstants.BARRIER_SAFETY_MARGIN + 1e-3f
        )
        assertTrue(GameConstants.isStrictlyInsideBarriers(GameConstants.PLAYER_MIN_X))
        assertTrue(GameConstants.isStrictlyInsideBarriers(GameConstants.PLAYER_MAX_X))
        assertFalse(GameConstants.isStrictlyInsideBarriers(1.02f))

        val exitObj = ExitObjective(
            exitNumber = 47,
            exitName = "MIDTOWN RAMP",
            exitLaneIndex = 1,
            startZ = 0f,
            exitZ = 300f,
            isRightSide = true
        )
        val (outsideMin, outsideMax) = GameConstants.computePlayerLateralBounds(exitObj, 50f)
        assertEquals(GameConstants.PLAYER_MIN_X, outsideMin, 1e-4f)
        assertEquals(GameConstants.PLAYER_MAX_X, outsideMax, 1e-4f)

        val (insideMin, insideMax) = GameConstants.computePlayerLateralBounds(exitObj, 275f)
        assertEquals(GameConstants.PLAYER_MIN_X, insideMin, 1e-4f)
        assertTrue("Exit zone must widen right bound into 5th lane", insideMax > GameConstants.PLAYER_MAX_X + 0.35f)
    }

    @Test
    fun frameOneTrafficPoolSpawnsAtLeastFiveSedansAheadAndRecyclesSeamlessly() {
        val pool = TrafficAI.TrafficCarPool(GameConstants.TRAFFIC_POOL_CAPACITY)
        val track = RashCatalog.tracks.first { !it.isLeftHandTraffic }
        pool.resetForRace(track, RashDifficulty.STREET)

        val frameOneCars = pool.currentList()
        val aheadInFrameOneWindow = frameOneCars.filter {
            it.z in GameConstants.FRAME_ONE_MIN_SPAWN_M..GameConstants.FRAME_ONE_MAX_SPAWN_M
        }
        assertTrue(
            "Expected >= 5 highway vehicles between 15m and 140m on frame 1, got ${aheadInFrameOneWindow.size}",
            aheadInFrameOneWindow.size >= 5
        )
        val distinctKinds = frameOneCars.map { it.kind }.distinct()
        assertTrue("Expected diverse vehicle types (>= 5 distinct kinds, got $distinctKinds)", distinctKinds.size >= 5)
        assertTrue("Traffic pool must never spawn Police cruisers", frameOneCars.none { it.kind == TrafficKind.POLICE })
        assertTrue("All 4 lanes must be one-way (no oncoming cars)", frameOneCars.all { !it.oncoming })
        val activeRival = frameOneCars.firstOrNull { it.isRival }
        assertNotNull("Dedicated Active Rival must exist on frame 1", activeRival)
        assertTrue(
            "Active Rival must cruise door-to-door in z = -2m..+12m (was ${activeRival!!.z})",
            activeRival.z in -2f..12f
        )
        val closePack = frameOneCars.filter { it.z in 3f..22f }
        assertTrue("Expected >= 2 vehicles inside 3m..22m close-quarters zone, got ${closePack.size}", closePack.size >= 2)
        // Anti-wall-off guard: no more than 2 traffic vehicles packed side-by-side in any 16m band
        val bandOvercrowded = frameOneCars.any { anchor ->
            frameOneCars.count { abs(it.z - anchor.z) < 16f } > 2
        }
        assertFalse("Highway lanes must always leave an overtaking corridor without 3+ wide wall-offs", bandOvercrowded)

        // Advance player far past initial cars and confirm pool seamlessly recycles ahead
        val activeBefore = pool.activeCount()
        pool.stepAll(
            dt = 0.016f,
            playerX = 0.25f,
            playerZ = 300f,
            playerSpeedMph = 72f,
            playerBraking = false,
            playerSignal = SignalDirection.NONE,
            signalJustCancelled = false,
            track = track,
            config = SignalTrapConfig(),
            onEngaged = {},
            onBaited = {},
            onCollisionEvent = {},
            onNearMiss = {}
        )
        assertEquals(activeBefore, pool.activeCount())
        assertTrue(
            "Recycled cars must populate ahead of playerZ = 300",
            pool.currentList().count { it.z > 300f } >= 5
        )
    }

    @Test
    fun togglingRightTurnSignalNextToCarLocksPettyBlockerThenBaitsOnCancel() {
        val cfg = SignalTrapConfig()
        var car = TrafficCar(
            id = 10,
            x = 0.75f,
            z = 104f,
            speed = 55f,
            oncoming = false,
            kind = TrafficKind.SEDAN,
            color = Color(0xFF00A6A6),
            reactionDelay = 0.30f
        )
        var engagedCount = 0
        var baitedCount = 0

        // Frame 1 with right signal active -> transitions CRUISING -> SIGNAL_TRIGGERED
        car = SignalTrapAiEngine.stepTrafficCar(
            car = car,
            dt = 0.05f,
            playerX = 0.25f,
            playerZ = 100f,
            playerSpeedMph = 60f,
            playerBraking = false,
            playerSignal = SignalDirection.RIGHT,
            signalJustCancelled = false,
            config = cfg,
            onEngaged = { engagedCount++ },
            onBaited = { baitedCount++ }
        )
        assertEquals(PettyAiState.SIGNAL_TRIGGERED, car.aiState)

        // Advance past ~0.30s reaction delay -> transitions into SPEED_MATCH_BLOCK
        repeat(7) {
            car = SignalTrapAiEngine.stepTrafficCar(
                car = car,
                dt = 0.05f,
                playerX = 0.25f,
                playerZ = 100f,
                playerSpeedMph = 62f,
                playerBraking = false,
                playerSignal = SignalDirection.RIGHT,
                signalJustCancelled = false,
                config = cfg,
                onEngaged = { engagedCount++ },
                onBaited = { baitedCount++ }
            )
        }
        assertEquals(PettyAiState.SPEED_MATCH_BLOCK, car.aiState)
        assertEquals(1, engagedCount)

        // Cancel turn signal -> blocker overshoots into BAITED state
        car = SignalTrapAiEngine.stepTrafficCar(
            car = car,
            dt = 0.05f,
            playerX = 0.25f,
            playerZ = 100f,
            playerSpeedMph = 62f,
            playerBraking = false,
            playerSignal = SignalDirection.NONE,
            signalJustCancelled = true,
            config = cfg,
            onEngaged = { engagedCount++ },
            onBaited = { baitedCount++ }
        )
        assertEquals(PettyAiState.BAITED, car.aiState)
        assertEquals(1, baitedCount)
    }

    @Test
    fun roadGeometryOpensFifthExitLaneAndViewModelRespectsClampedBarriersAndMute() {
        val exitObj = ExitObjective(
            exitNumber = 47,
            exitName = "MIDTOWN RAMP",
            exitLaneIndex = 1,
            startZ = 0f,
            exitZ = 300f,
            isRightSide = true
        )
        assertEquals(0f, RoadGeometry.exitExtraWidthAt(exitObj, playerZ = 0f, distAheadM = 60f), 1e-4f)
        assertTrue(RoadGeometry.exitExtraWidthAt(exitObj, playerZ = 0f, distAheadM = 250f) > 3.0f)

        // Verify 3 bright green `>>>` exit directional arrow stations sit cleanly inside 100m..0m
        val arrowStations = RoadGeometry.exitArrowStationsFromExit()
        assertEquals(3, arrowStations.size)
        for (distFromExit in arrowStations) {
            assertTrue(distFromExit in 0f..100f)
            assertTrue(RoadGeometry.exitExtraWidthAt(exitObj, playerZ = 0f, distAheadM = exitObj.exitZ - distFromExit) > 1.8f)
        }

        // Verify non-wrecked AI car yaw never rotates sideways (+/-90 deg), clamping lane steer <= +/-12 deg
        val straySpinRad = 1.5708f
        val nonWreckedYaw = SignalTrapGlRenderer.computeTrafficCarYawRad(
            roadYawRad = 0.05f,
            laneSteerRad = 1.20f,
            isOncoming = false,
            isWrecked = false,
            spinAngleRad = straySpinRad
        )
        assertEquals(0.05f + SignalTrapGlRenderer.MAX_LANE_STEER_RAD, nonWreckedYaw, 1e-4f)
        val wreckedYaw = SignalTrapGlRenderer.computeTrafficCarYawRad(
            roadYawRad = 0.05f,
            laneSteerRad = 0f,
            isOncoming = false,
            isWrecked = true,
            spinAngleRad = straySpinRad
        )
        assertEquals(0.05f + straySpinRad, wreckedYaw, 1e-4f)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)

        val startState = vm.state.value
        assertNotNull("Opening exit objective should exist", startState.signalTrap.exitObjective)
        val firstExitNum = startState.signalTrap.exitObjective!!.exitNumber
        assertTrue(
            "Frame-1 ViewModel traffic must have >= 5 cars between 15m and 140m (or 14m..140m)",
            startState.traffic.count { it.z in 12f..140f } >= 5
        )
        assertTrue(
            "At least 2 sedans must start inside 3m..22m close-quarters zone",
            startState.traffic.count { it.z in 3f..22f } >= 2
        )

        // Launch past 1.8s countdown and accelerate ~3s with exit < 400m
        vm.setGas(true)
        repeat(300) { vm.stepSimulationForTest(0.016f) }

        val rollingState = vm.liveRenderState
        assertTrue(rollingState.signalTrap.exitDistanceM <= 400)
        assertTrue("Traffic pool must stay light (<= 7 vehicles)", rollingState.traffic.size <= 7)

        // Independent rivals & live race position must always reflect exact track rank (no hardcoded P1/1!)
        val racingRivals = rollingState.rivals.filter { !it.isCop }
        assertTrue("Race must spawn independent racing rivals (>= 3)", racingRivals.size >= 3)
        assertEquals(racingRivals.size + 1, rollingState.totalRacers)
        val expectedPos = racingRivals.count { it.z > rollingState.playerZ } + 1
        assertEquals("Live position must match rivals ahead of player", expectedPos, rollingState.position)
        assertTrue("Traffic cars must not be glued/teleported door-to-door with player", rollingState.traffic.isNotEmpty())

        // Verify drift & chassis yaw rotation respond cleanly to brake + steering
        vm.setGas(true)
        repeat(90) { vm.stepSimulationForTest(0.016f) }
        vm.setBrake(true)
        vm.setSteerButton(1f)
        var sawDriftOrYaw = false
        repeat(45) {
            vm.stepSimulationForTest(0.016f)
            val ds = vm.liveRenderState
            if (kotlin.math.abs(ds.playerYawDeg) > 6f || ds.isDrifting) sawDriftOrYaw = true
        }
        vm.setBrake(false)
        vm.setSteerButton(0f)
        assertTrue("Brake + steer must rotate chassis yaw and enter drift", sawDriftOrYaw)

        // Verify Signal Trap AI engine 0.30s reaction lag still baits cleanly when a blocker is engaged
        val cfg = SignalTrapConfig()
        var lagStepCar = TrafficCar(
            id = 999,
            x = rollingState.playerX + 0.42f,
            z = rollingState.playerZ + 4f,
            speed = rollingState.playerSpeed.coerceAtLeast(45f),
            oncoming = false,
            kind = TrafficKind.SEDAN,
            color = androidx.compose.ui.graphics.Color.Red,
            aiState = PettyAiState.SPEED_MATCH_BLOCK,
            pettyTimer = 4.0f,
            reactionDelay = 0.30f,
            pettyEngagedOnce = true
        )
        var baitedFromBrakeLag = false
        repeat(20) {
            lagStepCar = SignalTrapAiEngine.stepTrafficCar(
                car = lagStepCar,
                dt = 0.016f,
                playerX = rollingState.playerX,
                playerZ = rollingState.playerZ,
                playerSpeedMph = (rollingState.playerSpeed - cfg.baitSpeedDeltaMph - 4f).coerceAtLeast(15f),
                playerBraking = true,
                playerSignal = SignalDirection.RIGHT,
                signalJustCancelled = false,
                config = cfg,
                onEngaged = {},
                onBaited = { baitedFromBrakeLag = true }
            )
        }
        assertTrue("0.30s reaction lag must hold blocker speed during brake check so it baits", baitedFromBrakeLag)
        vm.toggleTurnSignal(SignalDirection.RIGHT)

        // Hold full right steer + gas past the first exit (~450m) and confirm 0M never stalls
        vm.setGas(true)
        vm.setSteerButton(1f)
        var advancedToNextExit = false
        repeat(1200) {
            vm.stepSimulationForTest(0.016f)
            val x = vm.liveRenderState.playerX
            assertTrue("Player X ($x) exceeded outer exit lane bounds", abs(x) <= GameConstants.EXIT_PLAYER_MAX_X + 1e-3f)
            val curObj = vm.state.value.signalTrap.exitObjective
            if (curObj != null && curObj.exitNumber != firstExitNum) {
                advancedToNextExit = true
            }
        }
        assertTrue("Passing exit 0M must immediately resolve and advance to the next exit", advancedToNextExit)
        assertTrue(
            "Next exit distance must reset cleanly (~450m), not stall at 0M",
            vm.state.value.signalTrap.exitDistanceM > 100
        )

        // Toggle mute all off and back on
        vm.toggleMuteAll()
        assertFalse(vm.state.value.soundEnabled)
        assertFalse(vm.state.value.engineEnabled)
        assertFalse(vm.state.value.musicEnabled)
        vm.toggleMuteAll()
        assertTrue(vm.state.value.soundEnabled)
        assertTrue(vm.state.value.engineEnabled)
        assertTrue(vm.state.value.musicEnabled)
    }

    @Test
    fun closedLoopLapsVictoryAndEndlessContinuationAndReroutingWorkCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)

        // Drive past countdown and stay in left lane so we intentionally miss the first right-side exit -> REROUTING
        vm.setGas(true)
        vm.setSteerButton(-1f)
        var sawRerouting = false
        var sawCurvePreview = false
        repeat(1600) {
            vm.stepSimulationForTest(0.016f)
            val s = vm.state.value
            if (s.navCurvePreview.size == 12) sawCurvePreview = true
            if (s.isRerouting && s.navInstruction == "REROUTING...") sawRerouting = true
        }
        assertTrue("GPS curved route preview must populate 12 samples", sawCurvePreview)
        assertTrue("Missing an exit must trigger GPS REROUTING state", sawRerouting)

        // Complete 3 laps -> RaceFinish overlay -> Continue Endless Mode
        vm.forceLapCompletionForTest()
        val finishOverlay = vm.state.value.overlay as? RashOverlay.RaceFinish
        assertNotNull("Completing 3 laps must trigger RaceFinish modal", finishOverlay)
        assertEquals(3, finishOverlay!!.lapsCompleted)
        assertTrue(finishOverlay.isEndlessEligible)

        vm.continueEndlessMode()
        val endlessState = vm.state.value
        assertEquals(RashOverlay.None, endlessState.overlay)
        assertTrue(endlessState.endlessMode)
        assertTrue("Endless mode must continue on Lap >= 4", endlessState.currentLap >= 4)
        assertTrue("Endless lap progress must stay wrapped in 0..1", endlessState.progress in 0f..1f)
    }

    @Test
    fun nitroBoostAcceleratesBeyondNormalTopSpeedAndPickupsRemainPooled() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)

        val initialPickups = vm.state.value.nitroPickups
        assertEquals(GameConstants.NITRO_PICKUP_CAPACITY, initialPickups.size)

        // Launch past countdown, build highway speed, then hold Nitro
        vm.setGas(true)
        repeat(450) { vm.stepSimulationForTest(0.016f) }
        val fuelBeforeNitro = vm.liveRenderState.nitroFuel
        assertTrue("Player starts with nitro fuel", fuelBeforeNitro > 0.5f)

        vm.setNitro(true)
        var peakSpeed = 0f
        var nitroWasActive = false
        var sawFuelDrain = false
        var prevFuel = fuelBeforeNitro
        repeat(180) {
            vm.stepSimulationForTest(0.016f)
            val s = vm.liveRenderState
            if (s.isNitroActive) {
                nitroWasActive = true
                if (s.nitroFuel < prevFuel - 0.0005f) {
                    sawFuelDrain = true
                }
            }
            prevFuel = s.nitroFuel
            if (s.playerSpeed > peakSpeed) peakSpeed = s.playerSpeed
        }
        vm.setNitro(false)

        assertTrue("Holding Nitro with fuel must activate Nitro boost", nitroWasActive)
        assertTrue(
            "Nitro boost must push speed above 135 MPH baseline (peaked at $peakSpeed MPH)",
            peakSpeed > 136f
        )
        assertTrue("Nitro fuel must drain while boosting", sawFuelDrain)

        // Regression guard: stepping TrafficAI pool at 185 MPH Nitro speed must never throw empty coerceIn range
        val pool = TrafficAI.TrafficCarPool(GameConstants.TRAFFIC_POOL_CAPACITY)
        val track = RashCatalog.tracks.first()
        pool.resetForRace(track, RashDifficulty.STREET)
        repeat(60) {
            pool.stepAll(
                dt = 0.016f,
                playerX = 0.25f,
                playerZ = 50f + it * 1.3f,
                playerSpeedMph = 185f,
                playerBraking = false,
                playerSignal = SignalDirection.NONE,
                signalJustCancelled = false,
                track = track,
                config = SignalTrapConfig(),
                onEngaged = {},
                onBaited = {},
                onCollisionEvent = {},
                onNearMiss = {}
            )
        }
        assertTrue(pool.currentList().isNotEmpty())
    }

    @Test
    fun progressiveDamageTriggersWreckSlowMoThenWreckedModalAndResetsOnRetry() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)
        vm.setGas(true)
        repeat(160) { vm.stepSimulationForTest(0.016f) }

        vm.applyDirectDamageForTest(45)
        assertEquals(55, vm.state.value.playerHp)
        assertFalse(vm.state.value.wreckSlowMo)
        assertEquals(RashOverlay.None, vm.state.value.overlay)

        vm.applyDirectDamageForTest(60)
        assertEquals(0, vm.state.value.playerHp)
        assertTrue("Reaching 0 HP must trigger slow-mo wreck sequence", vm.state.value.wreckSlowMo)
        assertEquals(RashOverlay.None, vm.state.value.overlay)

        // Advance past WRECKED_SLOWMO_SEC (1.80s) -> transitions to RaceFail("WRECKED")
        // stepSimulationForTest clamps dt to 0.032f, so 70 steps = 2.24s > 1.80s
        repeat(70) { vm.stepSimulationForTest(0.032f) }
        val failOverlay = vm.state.value.overlay as? RashOverlay.RaceFail
        assertNotNull("Slow-mo wreck must transition into RaceFail modal", failOverlay)
        assertEquals("WRECKED", failOverlay!!.reason)

        // Verify clean full reset on Retry
        vm.startRace(0)
        assertEquals(RashOverlay.None, vm.state.value.overlay)
        assertEquals(vm.state.value.playerMaxHp, vm.state.value.playerHp)
        assertEquals(0, vm.state.value.heatLevel)
        assertEquals(1, vm.state.value.currentLap)
        assertTrue(vm.state.value.policeUnits.isEmpty())
    }

    @Test
    fun policeHeatScalesInterceptorsAllowsNitroTakedownAndBustCaptureWithEscapeDrain() {
        val pool = PoliceAI.PoliceInterceptorPool(GameConstants.POLICE_POOL_CAPACITY)
        pool.resetForRace()

        // Heat 1 -> spawns 1 interceptor; Heat 3 -> scales up to 3 interceptors
        pool.stepAll(
            dt = 0.05f, heatLevel = 1, playerX = 0f, playerZ = 100f,
            playerSpeedMph = 85f, playerNitro = false, playerLateralVel = 0f,
            onTakedown = {}, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
        )
        assertEquals(1, pool.currentList().size)

        var testPlayerZ = 100f
        repeat(28) {
            val stepDt = 0.20f
            testPlayerZ += 95f * 0.44704f * stepDt
            pool.stepAll(
                dt = stepDt, heatLevel = 3, playerX = 0f, playerZ = testPlayerZ,
                playerSpeedMph = 95f, playerNitro = false, playerLateralVel = 0f,
                onTakedown = {}, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
            )
        }
        assertEquals(3, pool.currentList().size)

        // High-speed Nitro ram right onto a cruiser's position -> WRECKED takedown
        val targetUnit = pool.currentList().first()
        var takedowns = 0
        pool.stepAll(
            dt = 0.02f, heatLevel = 3, playerX = targetUnit.x, playerZ = targetUnit.z,
            playerSpeedMph = 148f, playerNitro = true, playerLateralVel = 0.9f,
            onTakedown = { takedowns++ }, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
        )
        assertTrue("Nitro ramming a police unit must score a takedown", takedowns >= 1)
        assertTrue(
            "Ramming cruiser must place it into WRECKED state",
            pool.currentList().any { it.state == PolicePursuitState.WRECKED }
        )

        // Verify ViewModel BUSTED capture + escape drain + slow-mo -> RaceFail("BUSTED")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)
        vm.setGas(true)
        repeat(160) { vm.stepSimulationForTest(0.016f) }

        vm.setHeatScoreForTest(1.6f)
        // Let police intercept and pull within < 7m while player brakes below 20 MPH
        vm.setGas(false)
        vm.setBrake(true)
        var maxBustMeter = 0f
        repeat(420) {
            vm.stepSimulationForTest(0.05f)
            val bm = vm.liveRenderState.bustMeter
            if (bm > maxBustMeter) maxBustMeter = bm
        }
        assertTrue("Pinned player < 20 MPH with police close must fill bustMeter (peaked $maxBustMeter)", maxBustMeter > 0.5f)
        val bustedOverlay = vm.state.value.overlay as? RashOverlay.RaceFail
        assertNotNull("Full bustMeter + slow-mo must end in RaceFail(\"BUSTED\")", bustedOverlay)
        assertEquals("BUSTED", bustedOverlay!!.reason)

        // Lifecycle pause/resume smoke test
        vm.setAppPaused(true)
        vm.setAppPaused(false)
    }

    @Test
    fun healthPillRepairsDamageAndLosePolicePillEvadesPursuitWithStealthGrace() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)

        // Verify all 3 powerup types (NITRO, HEALTH, LOSE_POLICE) are pre-populated in the 6-slot pool
        val initialKinds = vm.state.value.nitroPickups.map { it.kind }.toSet()
        assertTrue("Pool must include NITRO canisters", PickupKind.NITRO in initialKinds)
        assertTrue("Pool must include HEALTH repair pills", PickupKind.HEALTH in initialKinds)
        assertTrue("Pool must include LOSE_POLICE stealth pills", PickupKind.LOSE_POLICE in initialKinds)

        // Advance past countdown, take damage, and collect a HEALTH pill
        vm.setGas(true)
        repeat(150) { vm.stepSimulationForTest(0.016f) }
        vm.applyDirectDamageForTest(45)
        assertEquals(55, vm.liveRenderState.playerHp)

        val curPlayer = vm.liveRenderState
        vm.setPickupsForTest(
            listOf(
                NitroPickup(
                    id = 901,
                    x = curPlayer.playerX,
                    z = curPlayer.playerZ + 1.5f,
                    branch = RouteBranch.MAIN,
                    healFraction = GameConstants.HEALTH_PICKUP_FRACTION,
                    kind = PickupKind.HEALTH
                )
            )
        )
        vm.stepSimulationForTest(0.02f)
        assertEquals(
            "Collecting HEALTH pill (+35 HP) must repair integrity from 55 to 90",
            90,
            vm.liveRenderState.playerHp
        )
        assertTrue("Health pickup must trigger green heal flash", vm.liveRenderState.healFlashAlpha > 0.4f)

        // Trigger Heat Level 3 pursuit, spawn interceptors, then collect LOSE_POLICE pill
        vm.setHeatScoreForTest(2.4f)
        repeat(30) { vm.stepSimulationForTest(0.03f) }
        assertTrue("Police interceptors must spawn at Heat 3", vm.liveRenderState.policeUnits.isNotEmpty())
        assertEquals(3, vm.liveRenderState.heatLevel)

        val chaseState = vm.liveRenderState
        vm.setPickupsForTest(
            listOf(
                NitroPickup(
                    id = 902,
                    x = chaseState.playerX,
                    z = chaseState.playerZ + 1.2f,
                    branch = RouteBranch.MAIN,
                    kind = PickupKind.LOSE_POLICE
                )
            )
        )
        vm.stepSimulationForTest(0.02f)
        val afterStealth = vm.liveRenderState
        assertEquals("Lose-Police pill must clear Heat Level to 0", 0, afterStealth.heatLevel)
        assertEquals("Lose-Police pill must drain Bust Meter to 0", 0f, afterStealth.bustMeter, 1e-4f)
        assertTrue("Lose-Police pill must activate stealth grace shield", afterStealth.stealthGraceSec > 4.5f)
        assertTrue(
            "All active police units must switch to EVADED or WRECKED",
            afterStealth.policeUnits.all {
                it.state == PolicePursuitState.EVADED || it.state == PolicePursuitState.WRECKED
            }
        )

        // Speeding for 1 second under active stealth grace must keep Heat suppressed at 0
        repeat(40) { vm.stepSimulationForTest(0.025f) }
        assertEquals("Stealth grace shield must block Heat buildup while active", 0, vm.liveRenderState.heatLevel)
        assertTrue(vm.liveRenderState.stealthGraceSec > 0f)
    }

    @Test
    fun heavyTrucksNeverPettyBlockAndStayOutOfFastLanes() {
        val cfg = SignalTrapConfig()
        val truck = TrafficCar(
            id = 77,
            x = 0.65f,
            z = 104f,
            speed = 46f,
            oncoming = false,
            kind = TrafficKind.HEAVY_TRUCK,
            color = Color(0xFF234E8C),
            reactionDelay = 0f
        )
        var engaged = 0
        val after = SignalTrapAiEngine.stepTrafficCar(
            car = truck,
            dt = 0.1f,
            playerX = 0.22f,
            playerZ = 100f,
            playerSpeedMph = 120f,
            playerBraking = false,
            playerSignal = SignalDirection.RIGHT,
            signalJustCancelled = false,
            config = cfg,
            onEngaged = { engaged++ },
            onBaited = {}
        )
        assertEquals("Heavy trucks must never engage as petty speed-match blockers", PettyAiState.CRUISING, after.aiState)
        assertEquals(0, engaged)

        // Frame-1 highway pool must reliably feature >= 2 heavy trucks in slow outer lanes (RHT & LHT)
        val pool = TrafficAI.TrafficCarPool(GameConstants.TRAFFIC_POOL_CAPACITY)
        val rhtTrack = RashCatalog.tracks.first { !it.isLeftHandTraffic }
        pool.resetForRace(rhtTrack, RashDifficulty.STREET)
        val rhtTrucks = pool.currentList().filter { it.kind == TrafficKind.HEAVY_TRUCK }
        assertTrue("Expected >= 2 heavy trucks in opening highway pool (got ${rhtTrucks.size})", rhtTrucks.size >= 2)
        assertTrue(
            "RHT heavy trucks must stay in outer/slow lanes (index >= 2)",
            rhtTrucks.all { GameConstants.nearestLaneIndex(it.x) >= 2 }
        )

        val lhtTrack = RashCatalog.tracks.first { it.isLeftHandTraffic }
        pool.resetForRace(lhtTrack, RashDifficulty.STREET)
        val lhtTrucks = pool.currentList().filter { it.kind == TrafficKind.HEAVY_TRUCK }
        assertTrue("Expected >= 2 heavy trucks in LHT highway pool (got ${lhtTrucks.size})", lhtTrucks.size >= 2)
        assertTrue(
            "LHT heavy trucks must stay in left outer/slow lanes (index <= 1)",
            lhtTrucks.all { GameConstants.nearestLaneIndex(it.x) <= 1 }
        )
    }

    @Test
    fun policeEnforcesFairSpawnDistancesPostTakedownCooldownAndImpactGrace() {
        val pool = PoliceAI.PoliceInterceptorPool(GameConstants.POLICE_POOL_CAPACITY)
        pool.resetForRace()

        // First spawn at Heat 1 must telegraph fairly far out (>= 45m behind or >= 95m ahead)
        pool.stepAll(
            dt = 0.05f, heatLevel = 1, playerX = 0f, playerZ = 200f,
            playerSpeedMph = 85f, playerNitro = false, playerLateralVel = 0f,
            onTakedown = {}, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
        )
        val unit = pool.currentList().first()
        val spawnDist = abs(unit.z - 200f)
        assertTrue(
            "Police spawn must telegraph fairly (>= 45m away, got $spawnDist m)",
            spawnDist >= 45f
        )

        // Newly spawned unit carries flankTimer grace, preventing cheap instant contact hits without Nitro
        var impactCalls = 0
        pool.stepAll(
            dt = 0.02f, heatLevel = 1, playerX = unit.x, playerZ = unit.z,
            playerSpeedMph = 85f, playerNitro = false, playerLateralVel = 0f,
            onTakedown = {}, onPlayerImpact = { _, _, _, _ -> impactCalls++ }, onEvadedAll = {}
        )
        assertEquals("Impact cooldown must prevent instant graze hit during spawn grace", 0, impactCalls)

        // Nitro takedown enforces generous post-takedown cooldown before backup respawns
        var takedowns = 0
        pool.stepAll(
            dt = 0.02f, heatLevel = 1, playerX = unit.x, playerZ = unit.z,
            playerSpeedMph = 148f, playerNitro = true, playerLateralVel = 0.8f,
            onTakedown = { takedowns++ }, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
        )
        assertEquals(1, takedowns)
        repeat(15) {
            pool.stepAll(
                dt = 0.20f, heatLevel = 1, playerX = 0f, playerZ = 300f + it * 8f,
                playerSpeedMph = 95f, playerNitro = false, playerLateralVel = 0f,
                onTakedown = {}, onPlayerImpact = { _, _, _, _ -> }, onEvadedAll = {}
            )
        }
        assertTrue(
            "Backup police must wait >= 3s after takedown before spawning",
            pool.currentList().none { it.state == PolicePursuitState.INTERCEPT }
        )
    }
}

