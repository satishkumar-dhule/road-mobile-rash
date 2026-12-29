package com.satishkumardhule.apexrash.ui.rash

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier
import com.satishkumardhule.apexrash.rash.NitroPickup
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.PickupKind
import com.satishkumardhule.apexrash.rash.RashCameraView
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeather
import com.satishkumardhule.apexrash.rash.RivalRider
import com.satishkumardhule.apexrash.rash.RoadHazard
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.RouteBranchSpec
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.rash.TrafficCar
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.ui.rash.StylizedCarRenderer.drawDaylightSkyAndHills
import com.satishkumardhule.apexrash.ui.rash.StylizedCarRenderer.drawGreenExitGantry
import com.satishkumardhule.apexrash.ui.rash.StylizedCarRenderer.drawStylizedPineTree
import com.satishkumardhule.apexrash.ui.rash.StylizedCarRenderer.drawStylizedSedan
import com.satishkumardhule.apexrash.ui.rash.canvas2d.FrostOverlayCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashActionSprites
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawHorizonVeil
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawMieHorizonScattering
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawPeripheralOpticFlow
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashFrostShaders
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashRenderShaders
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashTrailBuffer
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawAsphaltDebris
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawChopperSpotlight
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawCrashChromaticSplit
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawDirectionalImpactArc
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawHealRecoveryWash
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawImpactVisionShock
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawNearDeathTunnelVision
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawSlowMoCinemaBars
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorCracks
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorWaterDroplets
import com.satishkumardhule.apexrash.ui.rash.canvas2d.VisorCrackCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawCityFacade2D
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawFrostedFrame
import com.satishkumardhule.apexrash.ui.rash.canvas2d.CanvasScreenCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_CAR
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_CHEVRON
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_GANTRY
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_HAZARD
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_PICKUP
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_PROP
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DEPTH_RIVAL
import com.satishkumardhule.apexrash.ui.rash.canvas2d.DepthQueue
import com.satishkumardhule.apexrash.ui.rash.canvas2d.MetricNodePool
import com.satishkumardhule.apexrash.ui.rash.canvas2d.decodeOpaqueRgb565
import com.satishkumardhule.apexrash.ui.rash.canvas2d.findApproachFork
import com.satishkumardhule.apexrash.ui.rash.canvas2d.findForkAt
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val SkyDepthVignetteBrush = Brush.verticalGradient(
    0.0f to Color(0x420A0D12),
    0.42f to Color.Transparent,
    0.82f to Color.Transparent,
    1.0f to Color(0x5212161C)
)
private val StreakColorCyan = Color(0xFF00F0FF)
private val StreakColorVolt = Color(0xFFD6FF00)
private val ThreatColorCrimson = Color(0xFFFF1F4B)
private val PickupHealthRingColor = Color(0xFF2FB377)
private val PickupNitroRingColor = Color(0xFF53A9DB)

@Composable
fun ApexRashCanvas(
    state: RashUiState,
    onSteerDirect: (Float) -> Unit,
    onSteerRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val res = LocalContext.current.resources
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val biome = track.biome
    val playerBike = remember(state.playerBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
    }
    val skyRes = remember(track.index) { skyResForTrack(track) }
    val skyBitmap = remember(skyRes) { decodeOpaqueRgb565(res, skyRes) }
    val lockedLeftId = state.closestLeftRival?.id
    val lockedRightId = state.closestRightRival?.id
    val rallyPoster = remember { decodeOpaqueRgb565(res, R.drawable.img_poster_rally) }
    val highwayPoster = remember { decodeOpaqueRgb565(res, R.drawable.img_poster_highway) }
    val facadeGlass = remember { decodeOpaqueRgb565(res, R.drawable.img_facade_glass) }
    val facadeArtDeco = remember { decodeOpaqueRgb565(res, R.drawable.img_facade_artdeco) }
    val playerSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_player_bike) }
    val rivalSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_rival_bike) }
    val copSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_cop_bike) }
    val cattleSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_cattle) }
    val pedestrianSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_pedestrian) }
    val sedanSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_sedan) }
    val suvSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_suv) }
    val truckSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_truck) }
    val dogSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_dog) }
    val landslideSprite = remember { ImageBitmap.imageResource(res, R.drawable.img_char_landslide) }
    val actionSprites = remember {
        RashActionSprites(
            kickPose = ImageBitmap.imageResource(res, R.drawable.img_player_kick),
            punchPose = ImageBitmap.imageResource(res, R.drawable.img_player_punch),
            pipePose = ImageBitmap.imageResource(res, R.drawable.img_player_pipe),
            chainPose = ImageBitmap.imageResource(res, R.drawable.img_player_chain),
            crashRider = ImageBitmap.imageResource(res, R.drawable.img_action_crash_rider),
            crashPlayerBike = ImageBitmap.imageResource(res, R.drawable.img_crash_player_bike),
            crashRivalBike = ImageBitmap.imageResource(res, R.drawable.img_crash_rival_bike),
            crashCopBike = ImageBitmap.imageResource(res, R.drawable.img_crash_cop_bike),
            rivalPunchPose = ImageBitmap.imageResource(res, R.drawable.img_rival_punch),
            copBatonPose = ImageBitmap.imageResource(res, R.drawable.img_cop_baton)
        )
    }

    val quadPath = remember { Path() }
    val vistaPath = remember { Path() }
    val roadPt = remember { FloatArray(3) }
    val nodes = remember { MetricNodePool(initialCap = 64) }
    val depthQueue = remember { DepthQueue(initialCap = 128) }
    val screenCache = remember { CanvasScreenCache() }
    val trailBuffer = remember { RashTrailBuffer(capacity = 64) }
    val frostCache = remember { FrostOverlayCache() }
    val visorCrackCache = remember { VisorCrackCache() }
    val shimmerHandle = remember { RashFrostShaders.ShimmerShaderHandle() }
    val roadPbrHandle = remember { RashRenderShaders.RoadPbrShaderHandle() }
    val filmicPostHandle = remember { RashRenderShaders.FilmicPostShaderHandle() }
    val qualityTier = remember(state.graphicsQuality, state.calmMode) {
        EffectiveGraphicsTier.resolve(state.graphicsQuality, Build.VERSION.SDK_INT, state.calmMode)
    }
    val isSnowTrack = biome.weather == RashWeather.SNOW
    val isColdOrWet = biome.wetAsphalt || isSnowTrack || (biome.isNight && track.isUrban)
    val reflectionAlpha = when {
        biome.wetAsphalt -> 0.92f
        isSnowTrack -> 0.62f
        else -> 0.0f
    }
    val frostIntensity = when {
        isSnowTrack -> 0.72f
        biome.weather == RashWeather.RAIN && biome.isNight -> 0.44f
        biome.isNight && track.isUrban -> 0.30f
        else -> 0f
    }
    val isUrbanTrack = track.isUrban
    val envTint = remember(track.index) {
        RashAtmosphericOptics.computeEnvTint(track)
    }
    val horizonFog = remember(track.index) {
        RashAtmosphericOptics.computeHorizonFog(track)
    }

    // Smooth camera crane interpolation between CHASE / LOW / HOOD / HELMET / AERIAL / CINEMATIC!
    val targetCamZ = when (state.cameraView) {
        RashCameraView.CHASE -> 3.05f
        RashCameraView.LOW -> 2.28f
        RashCameraView.HOOD -> 0.42f
        RashCameraView.HELMET -> 0.52f
        RashCameraView.AERIAL -> 5.60f
        RashCameraView.CINEMATIC -> 3.65f
    }
    val targetCamH = when (state.cameraView) {
        RashCameraView.CHASE -> 2.10f
        RashCameraView.LOW -> 1.06f
        RashCameraView.HOOD -> 1.18f
        RashCameraView.HELMET -> 1.32f
        RashCameraView.AERIAL -> 4.65f
        RashCameraView.CINEMATIC -> 2.45f
    }
    val targetFovScale = when (state.cameraView) {
        RashCameraView.CHASE -> 1.00f
        RashCameraView.LOW -> 0.84f
        RashCameraView.HOOD -> 0.82f
        RashCameraView.HELMET -> 0.86f
        RashCameraView.AERIAL -> 1.05f
        RashCameraView.CINEMATIC -> 0.96f
    }
    val targetHorizonBase = when (state.cameraView) {
        RashCameraView.CHASE -> 0.415f
        RashCameraView.LOW -> 0.445f
        RashCameraView.HOOD -> 0.460f
        RashCameraView.HELMET -> 0.455f
        RashCameraView.AERIAL -> 0.355f
        RashCameraView.CINEMATIC -> 0.405f
    }
    val targetRollMult = when (state.cameraView) {
        RashCameraView.CHASE -> 1.2f
        RashCameraView.LOW -> 2.4f
        RashCameraView.HOOD -> 3.2f
        RashCameraView.HELMET -> 5.5f
        RashCameraView.AERIAL -> 0.5f
        RashCameraView.CINEMATIC -> 2.0f
    }

    val camZBase by animateFloatAsState(targetCamZ, spring(stiffness = Spring.StiffnessLow), label = "camZ")
    val camHBase by animateFloatAsState(targetCamH, spring(stiffness = Spring.StiffnessLow), label = "camH")
    val fovScale by animateFloatAsState(targetFovScale, spring(stiffness = Spring.StiffnessLow), label = "fov")
    val horizonAnchor by animateFloatAsState(targetHorizonBase, spring(stiffness = Spring.StiffnessLow), label = "horizon")
    val rollMult by animateFloatAsState(targetRollMult, spring(stiffness = Spring.StiffnessLow), label = "roll")

    Box(modifier = modifier) {
        val baseSegF = if (state.segments.isEmpty()) 0f else state.playerZ / RashCatalog.segmentLengthMeters
        val baseSeg = if (state.segments.isEmpty()) 0 else baseSegF.toInt().coerceIn(0, state.segments.lastIndex)
        val segFrac = (baseSegF - baseSeg).coerceIn(0f, 1f)
        val nextBaseSeg = if (state.segments.isEmpty()) 0 else (baseSeg + 1).coerceAtMost(state.segments.lastIndex)
        val smoothCurve = if (state.segments.isEmpty()) 0f else {
            state.segments[baseSeg].curve + (state.segments[nextBaseSeg].curve - state.segments[baseSeg].curve) * segFrac
        }
        val smoothSlope by animateFloatAsState(
            targetValue = state.roadSlope.coerceIn(-0.18f, 0.18f),
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            label = "smoothSlope"
        )
        val horizonRatio = (horizonAnchor + smoothSlope * 0.28f).coerceIn(0.32f, 0.50f)
        val smoothRollDeg by animateFloatAsState(
            targetValue = (state.playerLean * -rollMult + smoothCurve * 0.12f + state.impactRollOffset).coerceIn(-10.5f, 10.5f),
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "smoothRoll"
        )

        // Bright daylight sky & rolling green hills are rendered directly inside the unified Canvas below!

        // Unified Real-World Metric 3D Projection Canvas
        val roadDragEnabled = state.controlConfig.roadDragEnabled
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(roadDragEnabled) {
                    if (!roadDragEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        // Never hijack touches from bottom thumb controls!
                        if (down.position.y > size.height * 0.68f) return@awaitEachGesture
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val startX = down.position.x
                        val fullRange = w * 0.24f
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                onSteerRelease()
                                break
                            }
                            val raw = ((change.position.x - startX) / fullRange).coerceIn(-1f, 1f)
                            onSteerDirect(if (kotlin.math.abs(raw) < 0.04f) 0f else raw)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val segments = state.segments
            if (w < 10f || h < 10f || segments.isEmpty()) return@Canvas
            val lastSegIdx = segments.lastIndex
            val forks = state.forks
            val hasForks = forks.isNotEmpty()
            screenCache.ensureSizeBrushes(w, h)

            val isCockpit = state.cameraView == RashCameraView.HELMET
            val calmMult = if (state.calmMode) 0.15f else 1.0f
            // Subtle GFOV dynamic expansion (Diels speed-perception tuning: wider peripheral flow at high speed)
            val speedFov = 1f - ((state.playerSpeed - 55f) / 215f).coerceIn(0f, 0.14f)
            val camZ = camZBase.coerceAtLeast(0.45f)
            val camH = (camHBase + state.playerY * (if (isCockpit) 0.85f else 0.52f) +
                (state.suspOffset * (if (isCockpit) 0.55f else 0.18f)).coerceIn(-0.06f, 0.06f)).coerceAtLeast(0.65f)
            val focalPx = min(w * 0.92f, h * 0.54f) * fovScale * speedFov * (if (state.isNitroActive) 0.93f else 1.0f)
            val playerXM = state.playerX * MetricDims.ROAD_HALF_W

            // Heavy dual-frequency harmonic screen shake on crashes, takedowns & impacts (ultra-gentle in Calm Mode)
            val shakePhase = state.raceTimeSec * (if (state.crashTimer > 0f) 28f else 18f)
            val shakeAmpTotal = (state.shakeAmp * calmMult).coerceIn(0f, 0.85f)
            val lowThud = sin(shakePhase * 0.42f) * 0.65f
            val highRattle = cos(shakePhase * 1.9f) * 0.35f
            val shakeX = (sin(shakePhase) + lowThud) * shakeAmpTotal * w * 0.014f
            val shakeY = (cos(shakePhase * 1.15f) + highRattle) * shakeAmpTotal * h * 0.011f
            val horizonBaseY = h * horizonRatio + shakeY

            val curCurve = smoothCurve
            val baseElev = segments[baseSeg].elevation +
                (segments[nextBaseSeg].elevation - segments[baseSeg].elevation) * segFrac

            val rollDeg = smoothRollDeg

            // Hoist per-frame sunlit daylight highway invariants outside the segment loop
            val segLen = RashCatalog.segmentLengthMeters
            val dayFog = StylizedCarRenderer.DAY_HORIZON_FOG
            val fogDensityRoad = 0.0028f
            val fogDensityEntity = 0.0026f
            val groundEvenCol = StylizedCarRenderer.DAY_GRASS_EVEN
            val groundOddCol = StylizedCarRenderer.DAY_GRASS_ODD
            val cyberRoadA = StylizedCarRenderer.DAY_ASPHALT_EVEN
            val roadOddCol = StylizedCarRenderer.DAY_ASPHALT_ODD
            val bridgeWaterEven = Color(0xFF3E92CC)
            val bridgeWaterOdd = Color(0xFF3581B8)
            val bridgeVoidEven = StylizedCarRenderer.DAY_GRASS_EVEN
            val bridgeVoidOdd = StylizedCarRenderer.DAY_GRASS_ODD
            val tunnelRoadEven = StylizedCarRenderer.DAY_ASPHALT_EVEN
            val tunnelRoadOdd = StylizedCarRenderer.DAY_ASPHALT_ODD
            val bridgeRoadEven = Color(0xFF5A626E)
            val bridgeRoadOdd = Color(0xFF505762)
            val urbanCurbEven = Color(0xFFE7ECEF)
            val urbanCurbOdd = Color(0xFFD0D7DC)
            val shoulderBridgeCol = Color(0xFFB5BBC2)
            val shoulderDirtCol = StylizedCarRenderer.DAY_SHOULDER_EVEN
            val shoulderEvenCol = StylizedCarRenderer.DAY_SHOULDER_EVEN
            val shoulderOddCol = StylizedCarRenderer.DAY_SHOULDER_ODD
            val shoulderMeters = 9.8f
            val hasDirtWash = false
            val dirtWashBaseAlpha = 0f
            val gutterBaseAlpha = 0.14f
            val spMeters = 3.2f
            val spColor = Color.White.copy(alpha = 0.055f)
            val wetGlintColor = Color.White.copy(alpha = 0.08f)
            val baseCenterColor = Color(0xFFF4C542)
            val isLht = track.isLeftHandTraffic
            val railBridgeCol = StylizedCarRenderer.DAY_BARRIER_LIGHT
            val railEvenCol = StylizedCarRenderer.DAY_BARRIER_LIGHT
            val railOddCol = StylizedCarRenderer.DAY_BARRIER_MID
            val railHiBaseCol = Color.White
            val postBaseCol = StylizedCarRenderer.DAY_BARRIER_SHADE
            val oceanEvenCol = Color(0xFF3A9BDC)
            val oceanOddCol = Color(0xFF318CC8)
            val isMainBranch = state.activeBranch == RouteBranch.MAIN
            val isLeftBranch = state.activeBranch == RouteBranch.LEFT
            val activeExit = state.signalTrap.exitObjective
            val activeExitDistM = state.signalTrap.exitDistanceM

            rotate(degrees = rollDeg * 0.65f, pivot = Offset(w * 0.5f, h * 0.54f)) {
                // Bright warm afternoon blue sky, sun glow, stylized clouds & layered green rolling hills
                drawDaylightSkyAndHills(
                    w = w,
                    horizonY = horizonBaseY,
                    skyOffset = state.skyOffset,
                    playerX = state.playerX,
                    timeSec = state.raceTimeSec
                )

                // Sunlit grassy terrain base beneath horizon
                drawRect(
                    color = groundOddCol,
                    topLeft = Offset(-160f, horizonBaseY),
                    size = Size(w + 320f, h - horizonBaseY + 180f)
                )

                // Build exact metric curve & elevation nodes starting at distM = 0 (reusing pre-allocated pool!)
                val maxNodes = 54
                nodes.clear()

                val ppm0 = focalPx / camZ
                nodes.add(
                    segIndex = baseSeg,
                    distM = 0f,
                    zRel = camZ,
                    roadCenterX = w * 0.5f - playerXM * ppm0 + shakeX,
                    screenY = horizonBaseY + camH * ppm0,
                    roadHalfW = MetricDims.ROAD_HALF_W * ppm0,
                    ppm = ppm0
                )

                var curveDx = -(curCurve * segFrac) * 0.028f
                var curveWorldX = 0f
                for (n in 1..maxNodes) {
                    val sIdx = (baseSeg + n).coerceAtMost(lastSegIdx)
                    val seg = segments[sIdx]
                    val distM = (n - segFrac) * segLen
                    val zRel = camZ + distM
                    val ppm = focalPx / zRel

                    curveDx += seg.curve * 0.028f
                    curveWorldX += curveDx
                    val relElev = seg.elevation - baseElev
                    val screenY = horizonBaseY + (camH - relElev) * ppm
                    val roadCenterX = w * 0.5f + (curveWorldX - playerXM) * ppm + shakeX
                    val halfW = MetricDims.ROAD_HALF_W * ppm

                    nodes.add(sIdx, distM, zRel, roadCenterX, screenY, halfW, ppm)
                }

                // Extend solid foreground asphalt apron cleanly below screen edge
                if (nodes.count > 0) {
                    val first = nodes.get(0)
                    if (first.screenY < h + 100f) {
                        drawRect(
                            color = roadOddCol,
                            topLeft = Offset(-160f, first.screenY - 2f),
                            size = Size(w + 320f, h - first.screenY + 180f)
                        )
                    }
                }

                val finishSeg = (state.trackLength / segLen).toInt()
                depthQueue.clear()

                // Record live tire-skid / ice-scratch / nitro wake ribbon into zero-GC ring buffer
                trailBuffer.record(
                    playerX = state.playerX,
                    playerZ = state.playerZ,
                    playerY = state.playerY,
                    speed = state.playerSpeed,
                    tireSlip = state.tireSlip,
                    nitro = state.isNitroActive,
                    wetOrSnow = isColdOrWet
                )

                // Helpers for real 3D multi-path road splits & parallel corridor rendering
                fun splitEnvelope(z: Float, fStart: Float, fEnd: Float): Float {
                    if (z <= fStart || z >= fEnd) return 0f
                    val ramp = 90f
                    val raw = when {
                        z < fStart + ramp -> ((z - fStart) / ramp).coerceIn(0f, 1f)
                        z > fEnd - ramp -> ((fEnd - z) / ramp).coerceIn(0f, 1f)
                        else -> 1f
                    }
                    return raw * raw * (3f - 2f * raw)
                }

                // Back-to-front highway surface, bridge decks, tunnels, markings & W-beam rails
                for (i in nodes.lastIndex downTo 1) {
                    val far = nodes.get(i)
                    val near = nodes.get(i - 1)
                    if (near.screenY <= far.screenY + 0.15f) continue

                    val seg = segments[far.segIndex]
                    val farZ = far.segIndex * segLen
                    val segFork = if (hasForks) findForkAt(forks, farZ) else null
                    val segBranchSpec: RouteBranchSpec? = if (segFork != null && !isMainBranch) {
                        if (isLeftBranch) segFork.left else segFork.right
                    } else null
                    val segInTunnel = false
                    val segOnBridge = false
                    val segDirt = 0f

                    val bandEven = (far.segIndex / 2) % 2 == 0
                    val segFog = RashAtmosphericOptics.aerialScattering(
                        distM = far.distM,
                        startM = 115f,
                        density = fogDensityRoad,
                        maxFog = 0.58f
                    )
                    val rawGroundColor = if (bandEven) groundEvenCol else groundOddCol
                    val rawRoadColor = if (bandEven) cyberRoadA else roadOddCol
                    val rawRumbleColor = if (bandEven) urbanCurbEven else urbanCurbOdd
                    val groundColor = if (segFog > 0f) lerp(rawGroundColor, dayFog, segFog) else rawGroundColor
                    val roadColor = if (segFog > 0f) lerp(rawRoadColor, dayFog, segFog * 0.65f) else rawRoadColor
                    val rumbleColor = if (segFog > 0f) lerp(rawRumbleColor, dayFog, segFog * 0.55f) else rawRumbleColor
                    val paintFade = (1f - segFog * 0.48f).coerceIn(0.35f, 1f)

                    // Terrain or deep water/valley beneath bridges
                    drawRect(
                        color = groundColor,
                        topLeft = Offset(-120f, far.screenY),
                        size = Size(w + 240f, near.screenY - far.screenY + 1.5f)
                    )

                    // Pacific Coast ocean whitecap shimmer on left cliff
                    if (biome.hasOceanLeft && !seg.onBridge) {
                        val oceanRight = (far.roadCenterX - far.roadHalfW * 1.45f).coerceAtLeast(0f)
                        if (oceanRight > 0f) {
                            val oceanBase = if (bandEven) oceanEvenCol else oceanOddCol
                            drawRect(
                                color = if (segFog > 0f) lerp(oceanBase, horizonFog, segFog) else oceanBase,
                                topLeft = Offset(-120f, far.screenY),
                                size = Size(oceanRight + 120f, near.screenY - far.screenY + 1.5f)
                            )
                            if (far.segIndex % 4 == 0) {
                                drawLine(
                                    Color(0x44DCF5FF).copy(alpha = 0.27f * paintFade),
                                    Offset(oceanRight - 22f * far.ppm, far.screenY),
                                    Offset(oceanRight - 4f * far.ppm, far.screenY),
                                    strokeWidth = (0.35f * far.ppm).coerceIn(1f, 3.5f)
                                )
                            }
                        }
                    }

                    // Gravel shoulder or concrete urban sidewalk/bridge apron
                    val shFar = shoulderMeters * far.ppm
                    val shNear = shoulderMeters * near.ppm
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - shFar, far.screenY)
                    quadPath.lineTo(far.roadCenterX + shFar, far.screenY)
                    quadPath.lineTo(near.roadCenterX + shNear, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - shNear, near.screenY + 1.4f)
                    quadPath.close()
                    val rawShoulder = when {
                        seg.onBridge -> shoulderBridgeCol
                        track.dirtAmount > 0.35f -> shoulderDirtCol
                        bandEven -> shoulderEvenCol
                        else -> shoulderOddCol
                    }
                    drawPath(
                        quadPath,
                        color = if (segFog > 0f && !seg.inTunnel) lerp(rawShoulder, horizonFog, segFog) else rawShoulder
                    )

                    // Asphalt highway surface with subtle convex road-crown shading (darker gutters, brighter center crown)
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - far.roadHalfW, far.screenY)
                    quadPath.lineTo(far.roadCenterX + far.roadHalfW, far.screenY)
                    quadPath.lineTo(near.roadCenterX + near.roadHalfW, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - near.roadHalfW, near.screenY + 1.4f)
                    quadPath.close()
                    drawPath(quadPath, color = roadColor)

                    // Subtle dusty dirt-patch wash on unpaved/rough regional tracks (Chambal, Leh-Manali, Redline Canyon)
                    if (hasDirtWash && !seg.inTunnel && !seg.onBridge && (far.segIndex % 7 in 0..1)) {
                        val dirtCol = Color(0xFF8A5D3B).copy(alpha = dirtWashBaseAlpha * paintFade)
                        drawPath(quadPath, color = dirtCol)
                    }

                    // Curb-side dark ambient-occlusion gutter strips giving the highway realistic 3D slab curvature
                    val gutterFar = 1.05f * far.ppm
                    val gutterNear = 1.05f * near.ppm
                    val gutterCol = Color.Black.copy(alpha = gutterBaseAlpha * paintFade)
                    for (side in -1..1 step 2) {
                        val fEdge = far.roadCenterX + side * far.roadHalfW
                        val nEdge = near.roadCenterX + side * near.roadHalfW
                        quadPath.reset()
                        quadPath.moveTo(fEdge, far.screenY)
                        quadPath.lineTo(fEdge - side * gutterFar, far.screenY)
                        quadPath.lineTo(nEdge - side * gutterNear, near.screenY + 1.4f)
                        quadPath.lineTo(nEdge, near.screenY + 1.4f)
                        quadPath.close()
                        drawPath(quadPath, color = gutterCol)
                    }

                    // Urban sidewalk expansion joint lines on city tracks (grounding scale & motion speed)
                    if (isUrbanTrack && far.segIndex % 2 == 0) {
                        val jCol = Color.Black.copy(alpha = 0.22f * paintFade)
                        val jStroke = (0.09f * far.ppm).coerceIn(1f, 2.6f)
                        for (side in -1..1 step 2) {
                            val rEdge = far.roadCenterX + side * far.roadHalfW
                            val sEdge = far.roadCenterX + side * shFar
                            drawLine(jCol, Offset(rEdge, far.screenY), Offset(sEdge, far.screenY), jStroke)
                        }
                    }

                    // Steel bridge deck expansion joint strips
                    if (segOnBridge && far.segIndex % 2 == 0) {
                        drawLine(
                            Color(0xFF14181F).copy(alpha = paintFade),
                            Offset(far.roadCenterX - far.roadHalfW, far.screenY),
                            Offset(far.roadCenterX + far.roadHalfW, far.screenY),
                            strokeWidth = (0.18f * far.ppm).coerceIn(1f, 3.5f)
                        )
                    }

                    // Draw parallel alternate road branch & diverging gore divider so multi-path forks look dramatic in 3D!
                    if (segFork != null) {
                        val splitFrac = splitEnvelope(farZ, segFork.startZ, segFork.endZ)
                        val nearZ = near.segIndex * segLen
                        val splitNear = splitEnvelope(nearZ, segFork.startZ, segFork.endZ)
                        if (splitFrac > 0.02f) {
                            if (farZ < segFork.commitZ + 30f || isMainBranch) {
                                // Painted gore chevron triangle splitting LEFT vs RIGHT right under the approach
                                val goreHalfF = (0.25f + splitFrac * 1.45f) * far.ppm
                                val goreHalfN = (0.25f + splitNear * 1.45f) * near.ppm
                                quadPath.reset()
                                quadPath.moveTo(far.roadCenterX - goreHalfF, far.screenY)
                                quadPath.lineTo(far.roadCenterX + goreHalfF, far.screenY)
                                quadPath.lineTo(near.roadCenterX + goreHalfN, near.screenY + 1.4f)
                                quadPath.lineTo(near.roadCenterX - goreHalfN, near.screenY + 1.4f)
                                quadPath.close()
                                drawPath(quadPath, Color(0xFF282E38).copy(alpha = 0.92f * paintFade))
                                val chevCol = (if (bandEven) Color(0xFFFFD166) else Color(0xFFF1F5F9)).copy(alpha = 0.85f * paintFade)
                                val chevStroke = (0.16f * near.ppm).coerceIn(1f, 4f)
                                drawLine(
                                    chevCol,
                                    Offset(far.roadCenterX - goreHalfF * 0.72f, far.screenY),
                                    Offset(near.roadCenterX - goreHalfN * 0.72f, near.screenY),
                                    strokeWidth = chevStroke
                                )
                                drawLine(
                                    chevCol,
                                    Offset(far.roadCenterX + goreHalfF * 0.72f, far.screenY),
                                    Offset(near.roadCenterX + goreHalfN * 0.72f, near.screenY),
                                    strokeWidth = chevStroke
                                )
                            } else {
                                // Parallel alternate branch across the median gap!
                                val altSpec = if (isLeftBranch) segFork.right else segFork.left
                                val altDir = if (isLeftBranch) 1f else -1f
                                val sepM = 20.5f * splitFrac
                                val sepNearM = 20.5f * splitNear
                                val altElevF = (altSpec.elevOffset - (segBranchSpec?.elevOffset ?: 0f)) * splitFrac
                                val altElevN = (altSpec.elevOffset - (segBranchSpec?.elevOffset ?: 0f)) * splitNear
                                val altCxF = far.roadCenterX + altDir * sepM * far.ppm
                                val altCxN = near.roadCenterX + altDir * sepNearM * near.ppm
                                val altSyF = far.screenY - altElevF * far.ppm * 0.45f
                                val altSyN = near.screenY - altElevN * near.ppm * 0.45f
                                val altHwF = far.roadHalfW * 0.68f
                                val altHwN = near.roadHalfW * 0.68f

                                // Deck/cliff shadow beneath elevated parallel branch
                                if (altElevF > 1.2f) {
                                    drawLine(
                                        Color.Black.copy(alpha = 0.28f * paintFade),
                                        Offset(altCxF, far.screenY),
                                        Offset(altCxF, altSyF),
                                        strokeWidth = (0.45f * far.ppm).coerceIn(1f, 6f)
                                    )
                                }
                                quadPath.reset()
                                quadPath.moveTo(altCxF - altHwF, altSyF)
                                quadPath.lineTo(altCxF + altHwF, altSyF)
                                quadPath.lineTo(altCxN + altHwN, altSyN + 1.4f)
                                quadPath.lineTo(altCxN - altHwN, altSyN + 1.4f)
                                quadPath.close()
                                val altRoadCol = when {
                                    altSpec.inTunnel -> Color(0xFF191B20)
                                    altSpec.extraDirt > 0.2f -> lerp(roadColor, Color(0xFF7B5438), 0.48f)
                                    altSpec.onBridge -> Color(0xFF363E4A)
                                    else -> roadColor
                                }
                                drawPath(quadPath, color = if (segFog > 0f) lerp(altRoadCol, horizonFog, segFog) else altRoadCol)
                                if (bandEven) {
                                    drawLine(
                                        altSpec.archetype.accent.copy(alpha = 0.72f * paintFade),
                                        Offset(altCxF, altSyF),
                                        Offset(altCxN, altSyN),
                                        strokeWidth = (0.14f * near.ppm).coerceIn(1f, 3.5f)
                                    )
                                }
                            }
                        }
                    }

                    // Solar/neon specular sheen + micro aggregate shimmer (amplified on wet rain asphalt!)
                    val spFar = spMeters * far.ppm
                    val spNear = spMeters * near.ppm
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - spFar, far.screenY)
                    quadPath.lineTo(far.roadCenterX + spFar, far.screenY)
                    quadPath.lineTo(near.roadCenterX + spNear, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - spNear, near.screenY + 1.4f)
                    quadPath.close()
                    drawPath(quadPath, color = spColor)
                    if (biome.wetAsphalt && far.segIndex % 2 == 0) {
                        val glFar = 0.8f * far.ppm
                        drawLine(
                            color = wetGlintColor,
                            start = Offset(far.roadCenterX - glFar, far.screenY),
                            end = Offset(far.roadCenterX + glFar, far.screenY),
                            strokeWidth = (0.09f * far.ppm).coerceIn(1f, 3f)
                        )
                    }

                    // Unpaved dirt/sand/gravel roads (or dirt shortcuts!) naturally fade painted lane stripes & curb contrast
                    val dirtPaintMult = 1f - ((segDirt - 0.50f) / 0.50f).coerceIn(0f, 0.74f)

                    // Painted rumble curbs (softened on heavy dirt/desert roads so they feel unpaved)
                    val curbFar = 0.45f * far.ppm
                    val curbNear = 0.45f * near.ppm
                    val curbDrawColor = if (segDirt >= 0.68f) lerp(rumbleColor, roadColor, 0.55f) else rumbleColor
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - far.roadHalfW - curbFar, far.screenY)
                    quadPath.lineTo(far.roadCenterX - far.roadHalfW, far.screenY)
                    quadPath.lineTo(near.roadCenterX - near.roadHalfW, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - near.roadHalfW - curbNear, near.screenY + 1.4f)
                    quadPath.close()
                    drawPath(quadPath, color = curbDrawColor)

                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX + far.roadHalfW, far.screenY)
                    quadPath.lineTo(far.roadCenterX + far.roadHalfW + curbFar, far.screenY)
                    quadPath.lineTo(near.roadCenterX + near.roadHalfW + curbNear, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX + near.roadHalfW, near.screenY + 1.4f)
                    quadPath.close()
                    drawPath(quadPath, color = curbDrawColor)

                    // Painted reflective white shoulder lines (realistic highway edge markings)
                    val edgeStroke = (0.18f * near.ppm).coerceIn(1.2f, 5.2f)
                    val edgeLineCol = Color(0xFFE6ECF2).copy(alpha = (0.76f * paintFade * dirtPaintMult).coerceIn(0f, 0.85f))
                    for (side in -1..1 step 2) {
                        val edgeNorm = side * 0.966f
                        val pStart = Offset(far.roadCenterX + far.roadHalfW * edgeNorm, far.screenY)
                        val pEnd = Offset(near.roadCenterX + near.roadHalfW * edgeNorm, near.screenY)
                        drawLine(edgeLineCol, pStart, pEnd, strokeWidth = edgeStroke)
                    }

                    // Painted white dashed lane dividers for 4 real 3.7m lanes
                    if (bandEven && dirtPaintMult > 0.20f) {
                        val lwFar = 0.09f * far.ppm
                        val lwNear = 0.09f * near.ppm
                        val divCol = Color(0xFFE2E8F0).copy(alpha = (0.72f * paintFade * dirtPaintMult).coerceIn(0f, 0.82f))
                        for (side in -1..1 step 2) {
                            val divNorm = side * 0.5f
                            quadPath.reset()
                            quadPath.moveTo(far.roadCenterX + far.roadHalfW * divNorm - lwFar, far.screenY)
                            quadPath.lineTo(far.roadCenterX + far.roadHalfW * divNorm + lwFar, far.screenY)
                            quadPath.lineTo(near.roadCenterX + near.roadHalfW * divNorm + lwNear, near.screenY + 1.4f)
                            quadPath.lineTo(near.roadCenterX + near.roadHalfW * divNorm - lwNear, near.screenY + 1.4f)
                            quadPath.close()
                            drawPath(quadPath, color = divCol)
                        }
                    }

                    // Painted double solid centerline (road amber or white per region)
                    if (dirtPaintMult > 0.18f) {
                        val cOffFar = 0.15f * far.ppm
                        val cOffNear = 0.15f * near.ppm
                        val cStroke = (0.12f * near.ppm).coerceIn(1.2f, 4.4f)
                        val stripeCol = baseCenterColor.copy(alpha = (0.88f * paintFade * dirtPaintMult).coerceIn(0f, 0.92f))
                        for (cs in -1..1 step 2) {
                            drawLine(
                                stripeCol,
                                Offset(far.roadCenterX + cs * cOffFar, far.screenY),
                                Offset(near.roadCenterX + cs * cOffNear, near.screenY),
                                strokeWidth = cStroke
                            )
                        }
                    }

                    // Subtle road surface tar expansion joint seams (every 4th segment)
                    if (far.segIndex % 4 == 0 && segDirt < 0.55f) {
                        drawLine(
                            Color(0xFF0E1014).copy(alpha = 0.34f * paintFade),
                            Offset(far.roadCenterX - far.roadHalfW, far.screenY),
                            Offset(far.roadCenterX + far.roadHalfW, far.screenY),
                            strokeWidth = (0.06f * far.ppm).coerceIn(1f, 2.2f)
                        )
                    }

                    // Painted directional asphalt lane arrows so LHT vs RHT is unmistakably clear on frame 1!
                    if (segDirt < 0.72f && far.segIndex % 6 == 0 && !segInTunnel) {
                        val midY = (far.screenY + near.screenY) * 0.5f
                        val arrowAlpha = 0.34f * paintFade * dirtPaintMult
                        val awFar = 0.34f * far.ppm
                        val awNear = 0.34f * near.ppm
                        val sameArrowCol = Color(0xFFEAF7FF).copy(alpha = arrowAlpha)
                        val oppArrowCol = Color(0xFFFFD166).copy(alpha = arrowAlpha)
                        for (laneIdx in 0..3) {
                            val laneNorm = when (laneIdx) {
                                0 -> -0.68f
                                1 -> -0.26f
                                2 -> 0.26f
                                else -> 0.68f
                            }
                            val isSameDir = if (isLht) laneNorm < 0f else laneNorm > 0f
                            val lcxF = far.roadCenterX + far.roadHalfW * laneNorm
                            val lcxN = near.roadCenterX + near.roadHalfW * laneNorm
                            quadPath.reset()
                            if (isSameDir) {
                                quadPath.moveTo(lcxF, far.screenY + (near.screenY - far.screenY) * 0.14f)
                                quadPath.lineTo(lcxN + awNear, midY + (near.screenY - midY) * 0.48f)
                                quadPath.lineTo(lcxN - awNear, midY + (near.screenY - midY) * 0.48f)
                            } else {
                                quadPath.moveTo(lcxN, near.screenY - (near.screenY - far.screenY) * 0.12f)
                                quadPath.lineTo(lcxF + awFar, far.screenY + (midY - far.screenY) * 0.52f)
                                quadPath.lineTo(lcxF - awFar, far.screenY + (midY - far.screenY) * 0.52f)
                            }
                            quadPath.close()
                            drawPath(quadPath, color = if (isSameDir) sameArrowCol else oppArrowCol)
                        }
                    }

                    // Solid concrete Jersey barriers with sunlit top cap & soft inner shadow
                    val gOffFar = MetricDims.RAIL_OFFSET_X * far.ppm
                    val gOffNear = MetricDims.RAIL_OFFSET_X * near.ppm
                    val barrierH = 1.05f
                    val gHFar = barrierH * far.ppm
                    val gHNear = barrierH * near.ppm
                    val bBaseWFar = 0.56f * far.ppm
                    val bBaseWNear = 0.56f * near.ppm
                    val bTopWFar = 0.24f * far.ppm
                    val bTopWNear = 0.24f * near.ppm
                    val rawWallCol = if (bandEven) StylizedCarRenderer.DAY_BARRIER_LIGHT else StylizedCarRenderer.DAY_BARRIER_MID
                    val wallCol = if (segFog > 0f) lerp(rawWallCol, dayFog, segFog * 0.72f) else rawWallCol
                    val topCapCol = if (segFog > 0f) lerp(Color(0xFFF1F4F7), dayFog, segFog * 0.72f) else Color(0xFFF1F4F7)
                    val shadeCol = if (segFog > 0f) lerp(StylizedCarRenderer.DAY_BARRIER_SHADE, dayFog, segFog * 0.72f) else StylizedCarRenderer.DAY_BARRIER_SHADE
                    val wallShadowCol = Color(0xFF1D242C).copy(alpha = 0.22f * paintFade)
                    for (side in -1..1 step 2) {
                        val fx = far.roadCenterX + side * gOffFar
                        val nx = near.roadCenterX + side * gOffNear
                        // Cast inner road-edge shadow
                        quadPath.reset()
                        quadPath.moveTo(fx, far.screenY)
                        quadPath.lineTo(fx - side * bBaseWFar * 0.85f, far.screenY)
                        quadPath.lineTo(nx - side * bBaseWNear * 0.85f, near.screenY + 1.4f)
                        quadPath.lineTo(nx, near.screenY + 1.4f)
                        quadPath.close()
                        drawPath(quadPath, wallShadowCol)

                        // Concrete barrier vertical face
                        quadPath.reset()
                        quadPath.moveTo(fx - side * bBaseWFar * 0.15f, far.screenY)
                        quadPath.lineTo(fx + side * bBaseWFar * 0.55f, far.screenY - gHFar)
                        quadPath.lineTo(nx + side * bBaseWNear * 0.55f, near.screenY - gHNear)
                        quadPath.lineTo(nx - side * bBaseWNear * 0.15f, near.screenY + 1.4f)
                        quadPath.close()
                        drawPath(quadPath, if (side < 0) wallCol else shadeCol)

                        // Sunlit top cap edge of Jersey barrier
                        quadPath.reset()
                        quadPath.moveTo(fx + side * bBaseWFar * 0.55f, far.screenY - gHFar)
                        quadPath.lineTo(fx + side * (bBaseWFar * 0.55f + bTopWFar), far.screenY - gHFar)
                        quadPath.lineTo(nx + side * (bBaseWNear * 0.55f + bTopWNear), near.screenY - gHNear)
                        quadPath.lineTo(nx + side * bBaseWNear * 0.55f, near.screenY - gHNear)
                        quadPath.close()
                        drawPath(quadPath, topCapCol)

                        // Subtle amber/white safety reflector marker spaced along barrier top
                        if (far.segIndex % 4 == 0) {
                            val reflCol = if (side < 0) Color(0xFFF4B942) else Color.White
                            drawCircle(
                                reflCol.copy(alpha = 0.85f * paintFade),
                                (0.14f * far.ppm).coerceIn(1.2f, 3.6f),
                                Offset(fx + side * bBaseWFar * 0.45f, far.screenY - gHFar * 0.86f)
                            )
                        }
                    }

                    // Fork approach highway overhead gantry right before each junction mouth!
                    val approachFork = if (hasForks) findApproachFork(forks, segLen, far.segIndex) else null
                    if (approachFork != null) {
                        depthQueue.addGantry(far.distM, far, approachFork.left.archetype.accent, checkered = false)
                    }

                    // Checkered Finish Line Paint
                    if (far.segIndex == finishSeg) {
                        val cols = 12
                        val segH = (near.screenY - far.screenY).coerceAtLeast(8f)
                        val stepF = (far.roadHalfW * 2f) / cols
                        for (c in 0 until cols) {
                            drawRect(
                                color = if (c % 2 == 0) Color.White else Color(0xFF121417),
                                topLeft = Offset(far.roadCenterX - far.roadHalfW + c * stepF, far.screenY),
                                size = Size(stepF + 0.5f, segH)
                            )
                        }
                        depthQueue.addGantry(far.distM, far, Color(0xFFFFC107), checkered = true)
                    }

                    // Queue sharp-curve chevron arrows + roadside props & landmarks
                    if (seg.chevronSide != 0) {
                        depthQueue.addChevron(far.distM, far, seg.chevronSide)
                    }
                    if (!segInTunnel && seg.leftProp != RashPropKind.NONE) {
                        depthQueue.addProp(far.distM, far, -1, seg.leftProp, seg.propScale, seg.billboardColor)
                    }
                    if (!segInTunnel && seg.rightProp != RashPropKind.NONE) {
                        if (seg.rightProp == RashPropKind.GANTRY) {
                            depthQueue.addGantry(far.distM, far, track.accent, checkered = false)
                        } else {
                            depthQueue.addProp(far.distM, far, 1, seg.rightProp, seg.propScale, seg.billboardColor)
                        }
                    }
                }

                // Subtle bright daylight horizon haze blend (no dark night PBR glare)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to dayFog.copy(alpha = 0.52f),
                        1.0f to Color.Transparent,
                        startY = horizonBaseY - 4f,
                        endY = horizonBaseY + h * 0.08f
                    ),
                    topLeft = Offset(-160f, horizonBaseY - 4f),
                    size = Size(w + 320f, h * 0.085f)
                )

                // Queue stylized traffic sedans at exact fractional Z distance (no motorcycle rivals/hazards/pickups!)
                val traffic = state.traffic
                for (ti in 0 until traffic.size) {
                    val car = traffic[ti]
                    val distM = car.z - state.playerZ
                    if (distM in 0.5f..540f) depthQueue.addCar(distM, car)
                }

                fun sampleRoad(distM: Float, out: FloatArray, entityBranch: RouteBranch = RouteBranch.MAIN): Boolean {
                    val idxF = (distM / segLen + segFrac)
                    val lo = idxF.toInt().coerceIn(0, nodes.lastIndex)
                    val hi = (lo + 1).coerceAtMost(nodes.lastIndex)
                    val nLo = nodes.get(lo)
                    val nHi = nodes.get(hi)
                    val span = (nHi.distM - nLo.distM).coerceAtLeast(0.001f)
                    val t = ((distM - nLo.distM) / span).coerceIn(0f, 1f)
                    var rcX = nLo.roadCenterX + (nHi.roadCenterX - nLo.roadCenterX) * t
                    var sy = nLo.screenY + (nHi.screenY - nLo.screenY) * t
                    val ppm = focalPx / (camZ + distM)
                    if (ppm < 0.8f || sy > h * 1.48f) return false

                    // Shift entity visually onto the parallel road when riding on the alternate fork branch!
                    if (hasForks && entityBranch != RouteBranch.MAIN && !isMainBranch && entityBranch != state.activeBranch) {
                        val entZ = state.playerZ + distM
                        val f = findForkAt(forks, entZ)
                        if (f != null) {
                            val sp = splitEnvelope(entZ, f.startZ, f.endZ)
                            val altDir = if (isLeftBranch) 1f else -1f
                            val activeSpec = if (isLeftBranch) f.left else f.right
                            val altSpec = if (isLeftBranch) f.right else f.left
                            rcX += altDir * 20.5f * sp * ppm
                            sy -= (altSpec.elevOffset - activeSpec.elevOffset) * sp * ppm * 0.45f
                        }
                    }

                    out[0] = rcX
                    out[1] = sy
                    out[2] = ppm
                    return true
                }

                // Persistent skate-style tire skid, wet/ice wake & nitro trail ribbons (zero closure allocation!)
                if (sampleRoad(0.05f, roadPt)) {
                    trailBuffer.drawProjectedAt(
                        scope = this,
                        nearX = roadPt[0],
                        nearY = roadPt[1],
                        playerZ = state.playerZ,
                        playerX = state.playerX,
                        focalPx = focalPx,
                        camZ = camZ
                    )
                }

                depthQueue.sortDescending()
                for (qi in 0 until depthQueue.count) {
                    val item = depthQueue.get(qi)
                    when (item.kind) {
                        DEPTH_CHEVRON -> {
                            val node = item.node ?: continue
                            drawCornerChevron(node.roadCenterX, node.screenY, node.ppm, item.side, quadPath)
                        }
                        DEPTH_PROP -> {
                            val node = item.node ?: continue
                            val propFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 85f,
                                density = fogDensityEntity,
                                maxFog = 0.62f
                            )
                            // Replace all dark skyscrapers, billboards & city clutter with stylized low-poly pine trees!
                            drawStylizedPineTree(
                                roadCenterX = node.roadCenterX,
                                groundY = node.screenY,
                                ppm = node.ppm,
                                side = item.side,
                                scale = item.propScale.coerceIn(0.75f, 1.35f),
                                fogAlpha = propFog,
                                variant = node.segIndex + (if (item.side > 0) 1 else 0)
                            )
                        }
                        DEPTH_GANTRY -> {
                            val node = item.node ?: continue
                            val gantryFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 95f,
                                density = fogDensityEntity,
                                maxFog = 0.55f
                            )
                            val ex = activeExit
                            val signLabel = ex?.exitName ?: "HIGHWAY EXIT"
                            val signNum = ex?.exitNumber?.toString() ?: "42"
                            val signRight = ex?.isRightSide ?: !isLht
                            val distTxt = if (ex != null && activeExitDistM in 1..600) {
                                "${activeExitDistM}M"
                            } else {
                                "NEXT EXIT"
                            }
                            drawGreenExitGantry(
                                roadCenterX = node.roadCenterX,
                                groundY = node.screenY,
                                ppm = node.ppm,
                                exitLabel = signLabel,
                                exitNum = signNum,
                                isRightSide = signRight,
                                distLabel = distTxt,
                                checkered = item.checkered,
                                fogAlpha = gantryFog
                            )
                        }
                        DEPTH_CAR -> {
                            val car = item.car ?: continue
                            if (!sampleRoad(item.distM, roadPt, car.branch)) continue
                            val rcX = roadPt[0]
                            val sy = roadPt[1]
                            val ppm = roadPt[2]
                            val cx = rcX + (car.x * MetricDims.ROAD_HALF_W) * ppm
                            val entityFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 95f,
                                density = fogDensityEntity,
                                maxFog = 0.56f
                            )
                            val glossyColor = StylizedCarRenderer.SEDAN_PALETTE[
                                (car.id % StylizedCarRenderer.SEDAN_PALETTE.size).coerceAtLeast(0)
                            ]
                            drawStylizedSedan(
                                cx = cx,
                                groundY = sy,
                                ppm = ppm,
                                bodyColor = glossyColor,
                                isPlayer = false,
                                oncoming = car.oncoming,
                                isBraking = car.aiState == PettyAiState.BAITED,
                                blinkerDir = car.blinkerDir,
                                blinkOn = state.signalTrap.signalBlinkOn || (car.aiState == PettyAiState.SPEED_MATCH_BLOCK && ((state.raceTimeSec * 4f).toInt() % 2 == 0)),
                                isPettyBlocking = car.aiState == PettyAiState.SPEED_MATCH_BLOCK,
                                isBaited = car.aiState == PettyAiState.BAITED,
                                isWrecked = car.aiState == PettyAiState.WRECKED,
                                wheelPhase = (car.z * 0.45f) % 1f,
                                timeSec = state.raceTimeSec,
                                fogAlpha = entityFog
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Clean bright-daylight speed lines at high speed
            drawPeripheralOpticFlow(
                w = w,
                h = h,
                horizonBaseY = horizonBaseY,
                speed = state.playerSpeed,
                isNitro = state.isGasActive && state.playerSpeed > 95f,
                timeSec = state.raceTimeSec,
                calmMult = calmMult * 0.65f,
                sunColor = StylizedCarRenderer.DAY_SUN_CORE
            )

            // Player Stylized Vintage Glossy Red Sedan (replaces motorcycle & rider completely!)
            val playerPpm = focalPx / camZ
            val suspLiftPx = (state.suspOffset * playerPpm * 0.14f).coerceIn(-6f, 6f)
            val playerGroundY = horizonBaseY + camH * playerPpm + suspLiftPx
            val st = state.signalTrap
            drawStylizedSedan(
                cx = w * 0.5f + shakeX * 0.5f,
                groundY = playerGroundY,
                ppm = playerPpm * (if (isCockpit) 1.12f else 1.0f),
                bodyColor = Color(0xFFE63946),
                isPlayer = true,
                oncoming = false,
                isBraking = state.isBraking,
                blinkerDir = st.activeSignal,
                blinkOn = st.signalBlinkOn,
                lean = state.playerLean,
                pitch = state.pitch,
                wheelPhase = (state.playerZ * 0.55f) % 1f,
                timeSec = state.raceTimeSec,
                fogAlpha = 0f
            )

            // Stylized collision sparks & debris burst FX
            val sparks = state.sparks
            for (si in 0 until sparks.size) {
                val sp = sparks[si]
                val sx = sp.x * w
                val sy = sp.y * h
                drawLine(
                    color = sp.color.copy(alpha = sp.life.coerceIn(0f, 1f)),
                    start = Offset(sx, sy),
                    end = Offset(sx - sp.vx * 22f, sy - sp.vy * 22f),
                    strokeWidth = sp.size * (0.5f + sp.life * 0.6f),
                    cap = StrokeCap.Round
                )
            }

            if (state.flashAlpha > 0.01f) {
                drawRect(color = state.flashColor.copy(alpha = (state.flashAlpha * calmMult).coerceIn(0f, 0.18f)), size = size)
            }
        }
    }
}
