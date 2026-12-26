package com.satishkumardhule.apexrash.ui.rash

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCameraView
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeather
import com.satishkumardhule.apexrash.rash.RivalRider
import com.satishkumardhule.apexrash.rash.RoadHazard
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.RouteBranchSpec
import com.satishkumardhule.apexrash.rash.TrafficCar
import com.satishkumardhule.apexrash.ui.rash.canvas2d.FrostOverlayCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashActionSprites
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawHorizonVeil
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawMieHorizonScattering
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashAtmosphericOptics.drawPeripheralOpticFlow
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashFrostShaders
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashTrailBuffer
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawAsphaltDebris
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawChopperSpotlight
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawCrashChromaticSplit
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawSlowMoCinemaBars
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorCracks
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorWaterDroplets
import com.satishkumardhule.apexrash.ui.rash.canvas2d.VisorCrackCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawCityFacade2D
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawFrostedFrame
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class MetricNode(
    val segIndex: Int,
    val distM: Float,
    val zRel: Float,
    val roadCenterX: Float,
    val screenY: Float,
    val roadHalfW: Float,
    val ppm: Float
)

private sealed class DepthItem(val distM: Float) {
    class Prop(
        distM: Float,
        val node: MetricNode,
        val side: Int,
        val kind: RashPropKind,
        val propScale: Float,
        val bbColor: Color
    ) : DepthItem(distM)

    class Chevron(
        distM: Float,
        val node: MetricNode,
        val side: Int
    ) : DepthItem(distM)

    class Gantry(
        distM: Float,
        val node: MetricNode,
        val accent: Color,
        val checkered: Boolean
    ) : DepthItem(distM)

    class Car(distM: Float, val car: TrafficCar) : DepthItem(distM)
    class Rival(distM: Float, val rival: RivalRider) : DepthItem(distM)
    class Hazard(distM: Float, val hazard: RoadHazard) : DepthItem(distM)
}

@Composable
fun ApexRashCanvas(
    state: RashUiState,
    onSteerDirect: (Float) -> Unit,
    onSteerRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val res = LocalContext.current.resources
    val track = RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    val biome = track.biome
    val playerBike = RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
    val skyRes = skyResForTrack(track)
    val lockedLeftId = state.closestLeftRival?.id
    val lockedRightId = state.closestRightRival?.id
    val rallyPoster = remember { ImageBitmap.imageResource(res, R.drawable.img_poster_rally) }
    val highwayPoster = remember { ImageBitmap.imageResource(res, R.drawable.img_poster_highway) }
    val facadeGlass = remember { ImageBitmap.imageResource(res, R.drawable.img_facade_glass) }
    val facadeArtDeco = remember { ImageBitmap.imageResource(res, R.drawable.img_facade_artdeco) }
    val facadeCyber = remember { ImageBitmap.imageResource(res, R.drawable.img_facade_cyber) }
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
    val nodes = remember { ArrayList<MetricNode>(72) }
    val depthQueue = remember { ArrayList<DepthItem>(96) }
    val trailBuffer = remember { RashTrailBuffer(capacity = 64) }
    val frostCache = remember { FrostOverlayCache() }
    val visorCrackCache = remember { VisorCrackCache() }
    val shimmerHandle = remember { RashFrostShaders.ShimmerShaderHandle() }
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

    // Smooth camera crane interpolation between CHASE / LOW / HELMET / AERIAL!
    val targetCamZ = when (state.cameraView) {
        RashCameraView.CHASE -> 3.05f
        RashCameraView.LOW -> 2.28f
        RashCameraView.HELMET -> 0.52f
        RashCameraView.AERIAL -> 5.60f
    }
    val targetCamH = when (state.cameraView) {
        RashCameraView.CHASE -> 2.10f
        RashCameraView.LOW -> 1.06f
        RashCameraView.HELMET -> 1.32f
        RashCameraView.AERIAL -> 4.65f
    }
    val targetFovScale = when (state.cameraView) {
        RashCameraView.CHASE -> 1.00f
        RashCameraView.LOW -> 0.84f
        RashCameraView.HELMET -> 0.86f
        RashCameraView.AERIAL -> 1.05f
    }
    val targetHorizonBase = when (state.cameraView) {
        RashCameraView.CHASE -> 0.415f
        RashCameraView.LOW -> 0.445f
        RashCameraView.HELMET -> 0.455f
        RashCameraView.AERIAL -> 0.355f
    }
    val targetRollMult = when (state.cameraView) {
        RashCameraView.CHASE -> 1.2f
        RashCameraView.LOW -> 2.4f
        RashCameraView.HELMET -> 5.5f
        RashCameraView.AERIAL -> 0.5f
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
            targetValue = (state.playerLean * -rollMult + smoothCurve * 0.12f).coerceIn(-6.5f, 6.5f),
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "smoothRoll"
        )

        // Real painted panoramic skybox vista locked to the same gimbal roll as the highway!
        val isManhattanSky = state.selectedTrackIndex == 0
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction = (if (isManhattanSky) horizonRatio + 0.04f else horizonRatio + 0.11f).coerceAtMost(0.64f))
                .align(Alignment.TopCenter)
        ) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                alignment = if (isManhattanSky) Alignment.BottomCenter else Alignment.Center,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.34f
                        scaleY = if (isManhattanSky) 1.06f else 1.24f
                        rotationZ = smoothRollDeg * 0.55f
                        translationX = ((state.skyOffset * 14f) - state.playerX * 18f).coerceIn(-75f, 75f)
                    }
            )
        }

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
            if (w < 10f || h < 10f || state.segments.isEmpty()) return@Canvas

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
            val baseElev = state.segments[baseSeg].elevation +
                (state.segments[nextBaseSeg].elevation - state.segments[baseSeg].elevation) * segFrac

            val rollDeg = smoothRollDeg

            rotate(degrees = rollDeg, pivot = Offset(w * 0.5f, h * (if (isCockpit) 0.50f else 0.56f))) {
                // Multi-layer parallax mountains/mesas/skyline + volumetric sun shafts (zero-alloc path reuse!)
                drawParallaxVista(w, horizonBaseY, state.skyOffset, state.playerX, track, biome, vistaPath)

                // Hillaire-style Mie forward-scattering horizon glow & seamless skybox-to-ground dissolve
                drawMieHorizonScattering(
                    w = w,
                    horizonBaseY = horizonBaseY,
                    h = h,
                    skyOffset = state.skyOffset,
                    sunColor = biome.sunColor,
                    horizonFog = horizonFog,
                    groundBase = biome.groundB,
                    isNight = biome.isNight,
                    inTunnel = state.inTunnel,
                    isManhattanSky = isManhattanSky
                )

                // Base terrain ground fill beneath horizon
                drawRect(
                    color = biome.groundB,
                    topLeft = Offset(-120f, horizonBaseY),
                    size = Size(w + 240f, h - horizonBaseY + 160f)
                )

                // Build exact metric curve & elevation nodes starting at distM = 0 (reusing pre-allocated list!)
                val segLen = RashCatalog.segmentLengthMeters
                val maxNodes = 50
                nodes.clear()

                val ppm0 = focalPx / camZ
                nodes.add(
                    MetricNode(
                        segIndex = baseSeg,
                        distM = 0f,
                        zRel = camZ,
                        roadCenterX = w * 0.5f - playerXM * ppm0 + shakeX,
                        screenY = horizonBaseY + camH * ppm0,
                        roadHalfW = MetricDims.ROAD_HALF_W * ppm0,
                        ppm = ppm0
                    )
                )

                var curveDx = -(curCurve * segFrac) * 0.028f
                var curveWorldX = 0f
                for (n in 1..maxNodes) {
                    val sIdx = (baseSeg + n).coerceAtMost(state.segments.lastIndex)
                    val seg = state.segments[sIdx]
                    val distM = (n - segFrac) * segLen
                    val zRel = camZ + distM
                    val ppm = focalPx / zRel

                    curveDx += seg.curve * 0.028f
                    curveWorldX += curveDx
                    val relElev = seg.elevation - baseElev
                    val screenY = horizonBaseY + (camH - relElev) * ppm
                    val roadCenterX = w * 0.5f + (curveWorldX - playerXM) * ppm + shakeX
                    val halfW = MetricDims.ROAD_HALF_W * ppm

                    nodes.add(MetricNode(sIdx, distM, zRel, roadCenterX, screenY, halfW, ppm))
                }

                // Extend solid foreground asphalt apron cleanly below screen edge
                nodes.firstOrNull()?.let { first ->
                    if (first.screenY < h + 100f) {
                        drawRect(
                            color = biome.roadB,
                            topLeft = Offset(-120f, first.screenY - 2f),
                            size = Size(w + 240f, h - first.screenY + 160f)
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
                    val far = nodes[i]
                    val near = nodes[i - 1]
                    if (near.screenY <= far.screenY + 0.15f) continue

                    val seg = state.segments[far.segIndex]
                    val farZ = far.segIndex * segLen
                    val segFork = state.forks.firstOrNull { farZ >= it.startZ && farZ < it.endZ }
                    val segBranchSpec: RouteBranchSpec? = if (segFork != null && state.activeBranch != RouteBranch.MAIN) {
                        if (state.activeBranch == RouteBranch.LEFT) segFork.left else segFork.right
                    } else null
                    val segInTunnel = seg.inTunnel || (segBranchSpec?.inTunnel == true)
                    val segOnBridge = !segInTunnel && (seg.onBridge || (segBranchSpec?.onBridge == true))
                    val segDirt = (track.dirtAmount + (segBranchSpec?.extraDirt ?: 0f)).coerceIn(0f, 1f)

                    val bandEven = (far.segIndex / 2) % 2 == 0
                    // Exponential Beer-Lambert aerial perspective fog (keeps foreground crisp, scatters horizon softly)
                    val segFog = RashAtmosphericOptics.aerialScattering(
                        distM = far.distM,
                        startM = 95f,
                        density = if (biome.isNight) 0.0042f else 0.0036f,
                        maxFog = 0.68f
                    )
                    val rawGroundColor = when {
                        segOnBridge && biome.hasOceanLeft -> if (bandEven) Color(0xFF144B5E) else Color(0xFF113F4F)
                        segOnBridge -> if (bandEven) Color(0xFF101824) else Color(0xFF0C131C)
                        bandEven -> biome.groundA
                        else -> lerp(biome.groundA, biome.groundB, 0.58f)
                    }
                    val rawRoadColor = when {
                        segInTunnel -> if (bandEven) Color(0xFF1E1D1B) else Color(0xFF171614)
                        segOnBridge -> if (bandEven) Color(0xFF333942) else Color(0xFF2D323B)
                        bandEven -> biome.roadA
                        else -> lerp(biome.roadA, biome.roadB, 0.42f) // eliminates harsh OutRun zebra striping
                    }
                    val rawRumbleColor = when {
                        isUrbanTrack -> if (bandEven) Color(0xFF6A707A) else Color(0xFF565C66) // weathered concrete urban curb stones
                        bandEven -> biome.rumbleA
                        else -> biome.rumbleB
                    }
                    val groundColor = if (segFog > 0f && !segInTunnel) lerp(rawGroundColor, horizonFog, segFog) else rawGroundColor
                    val roadColor = if (segFog > 0f && !segInTunnel) lerp(rawRoadColor, horizonFog, segFog * 0.92f) else rawRoadColor
                    val rumbleColor = if (segFog > 0f && !segInTunnel) lerp(rawRumbleColor, horizonFog, segFog) else rawRumbleColor
                    val paintFade = (1f - segFog * 0.72f).coerceIn(0.18f, 1f)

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
                            val oceanBase = if (bandEven) Color(0xFF1A576B) else Color(0xFF164A5B)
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
                    val shFar = (if (isUrbanTrack) 9.8f else 8.9f) * far.ppm
                    val shNear = (if (isUrbanTrack) 9.8f else 8.9f) * near.ppm
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - shFar, far.screenY)
                    quadPath.lineTo(far.roadCenterX + shFar, far.screenY)
                    quadPath.lineTo(near.roadCenterX + shNear, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - shNear, near.screenY + 1.4f)
                    quadPath.close()
                    val rawShoulder = when {
                        seg.onBridge -> Color(0xFF474E59)
                        track.dirtAmount > 0.35f -> lerp(Color(0xFF494D54), Color(0xFF8C6244), track.dirtAmount * 0.72f)
                        bandEven -> Color(0xFF494D54)
                        else -> Color(0xFF41454C)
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
                    if (track.dirtAmount > 0.30f && !seg.inTunnel && !seg.onBridge && (far.segIndex % 7 in 0..1)) {
                        val dirtCol = Color(0xFF8A5D3B).copy(alpha = (0.14f + track.dirtAmount * 0.14f) * paintFade)
                        drawPath(quadPath, color = dirtCol)
                    }

                    // Curb-side dark ambient-occlusion gutter strips giving the highway realistic 3D slab curvature
                    val gutterFar = 1.05f * far.ppm
                    val gutterNear = 1.05f * near.ppm
                    val gutterCol = Color.Black.copy(alpha = (if (biome.isNight) 0.28f else 0.18f) * paintFade)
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
                            if (farZ < segFork.commitZ + 30f || state.activeBranch == RouteBranch.MAIN) {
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
                                drawLine(
                                    chevCol,
                                    Offset(far.roadCenterX - goreHalfF * 0.72f, far.screenY),
                                    Offset(near.roadCenterX - goreHalfN * 0.72f, near.screenY),
                                    strokeWidth = (0.16f * near.ppm).coerceIn(1f, 4f)
                                )
                                drawLine(
                                    chevCol,
                                    Offset(far.roadCenterX + goreHalfF * 0.72f, far.screenY),
                                    Offset(near.roadCenterX + goreHalfN * 0.72f, near.screenY),
                                    strokeWidth = (0.16f * near.ppm).coerceIn(1f, 4f)
                                )
                            } else {
                                // Parallel alternate branch across the median gap!
                                val altSpec = if (state.activeBranch == RouteBranch.LEFT) segFork.right else segFork.left
                                val altDir = if (state.activeBranch == RouteBranch.LEFT) 1f else -1f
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
                    val spFar = (if (biome.wetAsphalt) 3.8f else 2.1f) * far.ppm
                    val spNear = (if (biome.wetAsphalt) 3.8f else 2.1f) * near.ppm
                    quadPath.reset()
                    quadPath.moveTo(far.roadCenterX - spFar, far.screenY)
                    quadPath.lineTo(far.roadCenterX + spFar, far.screenY)
                    quadPath.lineTo(near.roadCenterX + spNear, near.screenY + 1.4f)
                    quadPath.lineTo(near.roadCenterX - spNear, near.screenY + 1.4f)
                    quadPath.close()
                    drawPath(
                        quadPath,
                        color = biome.sunColor.copy(alpha = if (biome.wetAsphalt) 0.14f else if (biome.isNight) 0.08f else 0.045f)
                    )
                    if (biome.wetAsphalt && far.segIndex % 2 == 0) {
                        val glFar = 0.8f * far.ppm
                        drawLine(
                            color = biome.sunColor.copy(alpha = 0.18f),
                            start = Offset(far.roadCenterX - glFar, far.screenY),
                            end = Offset(far.roadCenterX + glFar, far.screenY),
                            strokeWidth = (0.09f * far.ppm).coerceIn(1f, 3f)
                        )
                    }

                    // Unpaved dirt/sand/gravel roads (or dirt shortcuts!) naturally fade painted lane stripes & curb contrast
                    val dirtPaintMult = (1f - ((segDirt - 0.50f) / 0.50f).coerceIn(0f, 0.74f))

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

                    // Crisp white outer highway edge lines (fading naturally into horizon mist & dirt)
                    val edgeColor = Color.White.copy(alpha = 0.72f * paintFade * dirtPaintMult)
                    val edgeStroke = (0.16f * near.ppm).coerceIn(1f, 5f)
                    for (side in -1..1 step 2) {
                        val edgeNorm = side * 0.966f
                        drawLine(
                            edgeColor,
                            Offset(far.roadCenterX + far.roadHalfW * edgeNorm, far.screenY),
                            Offset(near.roadCenterX + near.roadHalfW * edgeNorm, near.screenY),
                            strokeWidth = edgeStroke
                        )
                    }

                    // Dashed white lane dividers for 4 real 3.7m lanes
                    if (bandEven && dirtPaintMult > 0.30f) {
                        val lwFar = 0.08f * far.ppm
                        val lwNear = 0.08f * near.ppm
                        val divCol = Color.White.copy(alpha = 0.68f * paintFade * dirtPaintMult)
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

                    // Regional centerline convention: WHITE in Europe/Oceania/Japan/Korea/HK, YELLOW/AMBER in Americas/India
                    if (dirtPaintMult > 0.28f) {
                        val cOffFar = 0.14f * far.ppm
                        val cOffNear = 0.14f * near.ppm
                        val cStroke = (0.11f * near.ppm).coerceIn(1f, 4.5f)
                        val baseCenterColor = if (track.usesWhiteCenterline) Color(0xFFF1F5F9) else biome.stripeColor
                        val stripeCol = baseCenterColor.copy(alpha = 0.90f * paintFade * dirtPaintMult)
                        for (cs in -1..1 step 2) {
                            drawLine(
                                stripeCol,
                                Offset(far.roadCenterX + cs * cOffFar, far.screenY),
                                Offset(near.roadCenterX + cs * cOffNear, near.screenY),
                                strokeWidth = cStroke
                            )
                        }
                    }

                    // Painted directional asphalt lane arrows so LHT vs RHT is unmistakably clear on frame 1!
                    if (segDirt < 0.72f && far.segIndex % 6 == 0 && !segInTunnel) {
                        val isLht = track.isLeftHandTraffic
                        val midY = (far.screenY + near.screenY) * 0.5f
                        val arrowAlpha = 0.34f * paintFade * dirtPaintMult
                        val awFar = 0.34f * far.ppm
                        val awNear = 0.34f * near.ppm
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
                            val arrowCol = (if (isSameDir) Color(0xFFEAF7FF) else Color(0xFFFFD166)).copy(alpha = arrowAlpha)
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
                            drawPath(quadPath, color = arrowCol)
                        }
                    }

                    // Multi-beveled metallic steel W-beam guardrails (cast shadow + dark steel underside + specular top bevel)
                    val gOffFar = MetricDims.RAIL_OFFSET_X * far.ppm
                    val gOffNear = MetricDims.RAIL_OFFSET_X * near.ppm
                    val railH = if (segOnBridge) 1.35f else MetricDims.RAIL_HEIGHT
                    val gHFar = railH * far.ppm
                    val gHNear = railH * near.ppm
                    val rawRailCol = if (segOnBridge) Color(0xFFD0D8E2) else if (bandEven) Color(0xFF9EA8B5) else Color(0xFF8A94A3)
                    val railCol = if (segFog > 0f && !segInTunnel) lerp(rawRailCol, horizonFog, segFog) else rawRailCol
                    val railHiCol = if (segFog > 0f && !segInTunnel) lerp(Color(0xFFEDF2F7), horizonFog, segFog) else Color(0xFFEDF2F7)
                    val postCol = if (segFog > 0f && !segInTunnel) lerp(Color(0xFF333944), horizonFog, segFog) else Color(0xFF333944)
                    val railStroke = (0.28f * near.ppm).coerceIn(1.4f, 10f)
                    val hiStroke = (0.09f * near.ppm).coerceIn(0.8f, 3.2f)
                    val postStroke = (0.16f * far.ppm).coerceIn(1f, 5.5f)
                    for (side in -1..1 step 2) {
                        val fx = far.roadCenterX + side * gOffFar
                        val nx = near.roadCenterX + side * gOffNear
                        drawLine(Color.Black.copy(alpha = 0.24f * paintFade), Offset(fx - side * 0.2f * far.ppm, far.screenY), Offset(nx - side * 0.2f * near.ppm, near.screenY), strokeWidth = railStroke * 0.9f)
                        if (far.segIndex % 2 == 0) {
                            drawLine(postCol, Offset(fx, far.screenY), Offset(fx, far.screenY - gHFar * 1.12f), strokeWidth = postStroke)
                        }
                        drawLine(railCol, Offset(fx, far.screenY - gHFar), Offset(nx, near.screenY - gHNear), strokeWidth = railStroke)
                        drawLine(railHiCol.copy(alpha = 0.72f * paintFade), Offset(fx, far.screenY - gHFar - hiStroke), Offset(nx, near.screenY - gHNear - hiStroke), strokeWidth = hiStroke)
                    }

                    // Tunnel interior stone vault ribs + warm sodium overhead lights!
                    if (segInTunnel) {
                        val tLeftF = far.roadCenterX - 9.4f * far.ppm
                        val tRightF = far.roadCenterX + 9.4f * far.ppm
                        val tTopF = far.screenY - 7.8f * far.ppm
                        val tLeftN = near.roadCenterX - 9.4f * near.ppm
                        val tRightN = near.roadCenterX + 9.4f * near.ppm
                        val tTopN = near.screenY - 7.8f * near.ppm
                        val wallCol = Color(0xFF211E1B).copy(alpha = if (bandEven) 0.90f else 0.80f)
                        quadPath.reset()
                        quadPath.moveTo(tLeftF, far.screenY); quadPath.lineTo(tLeftF, tTopF)
                        quadPath.lineTo(tLeftN, tTopN); quadPath.lineTo(tLeftN, near.screenY); quadPath.close()
                        drawPath(quadPath, wallCol)

                        quadPath.reset()
                        quadPath.moveTo(tRightF, far.screenY); quadPath.lineTo(tRightF, tTopF)
                        quadPath.lineTo(tRightN, tTopN); quadPath.lineTo(tRightN, near.screenY); quadPath.close()
                        drawPath(quadPath, wallCol)

                        quadPath.reset()
                        quadPath.moveTo(tLeftF, tTopF); quadPath.lineTo(tRightF, tTopF)
                        quadPath.lineTo(tRightN, tTopN); quadPath.lineTo(tLeftN, tTopN); quadPath.close()
                        drawPath(quadPath, Color(0xFF151412).copy(alpha = 0.92f))

                        if (far.segIndex % 2 == 0) {
                            drawCircle(Color(0xFFFFC15A).copy(alpha = 0.65f), (0.85f * far.ppm).coerceAtLeast(1.5f), Offset(far.roadCenterX - 3.6f * far.ppm, tTopF + 0.5f * far.ppm))
                            drawCircle(Color(0xFFFFC15A).copy(alpha = 0.65f), (0.85f * far.ppm).coerceAtLeast(1.5f), Offset(far.roadCenterX + 3.6f * far.ppm, tTopF + 0.5f * far.ppm))
                        }
                    }

                    // Fork approach highway overhead gantry right before each junction mouth!
                    val approachFork = state.forks.firstOrNull { (it.startZ / segLen).toInt() - 2 == far.segIndex }
                    if (approachFork != null) {
                        depthQueue.add(DepthItem.Gantry(far.distM, far, approachFork.left.archetype.accent, checkered = false))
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
                        depthQueue.add(DepthItem.Gantry(far.distM, far, Color(0xFFFFC107), checkered = true))
                    }

                    // Queue sharp-curve chevron arrows + roadside props & landmarks
                    if (seg.chevronSide != 0) {
                        depthQueue.add(DepthItem.Chevron(far.distM, far, seg.chevronSide))
                    }
                    if (!segInTunnel && seg.leftProp != RashPropKind.NONE) {
                        depthQueue.add(DepthItem.Prop(far.distM, far, -1, seg.leftProp, seg.propScale, seg.billboardColor))
                    }
                    if (!segInTunnel && seg.rightProp != RashPropKind.NONE) {
                        if (seg.rightProp == RashPropKind.GANTRY) {
                            depthQueue.add(DepthItem.Gantry(far.distM, far, track.accent, checkered = false))
                        } else {
                            depthQueue.add(DepthItem.Prop(far.distM, far, 1, seg.rightProp, seg.propScale, seg.billboardColor))
                        }
                    }
                }

                // Soft atmospheric mist along distant horizon vanishing point (matches Mie horizon scattering)
                drawHorizonVeil(
                    w = w,
                    horizonBaseY = horizonBaseY,
                    h = h,
                    horizonFog = horizonFog,
                    sunColor = biome.sunColor,
                    isNight = biome.isNight
                )

                // Queue ALL traffic, rivals & live hazards at exact fractional Z distance!
                for (car in state.traffic) {
                    val distM = car.z - state.playerZ
                    if (distM in 0.8f..520f) depthQueue.add(DepthItem.Car(distM, car))
                }
                for (rival in state.rivals) {
                    val distM = rival.z - state.playerZ
                    if (distM in 0.5f..520f) depthQueue.add(DepthItem.Rival(distM, rival))
                }
                for (hz in state.hazards) {
                    val distM = hz.z - state.playerZ
                    if (distM in 0.6f..460f) depthQueue.add(DepthItem.Hazard(distM, hz))
                }

                fun sampleRoad(distM: Float, out: FloatArray, entityBranch: RouteBranch = RouteBranch.MAIN): Boolean {
                    val idxF = (distM / segLen + segFrac)
                    val lo = idxF.toInt().coerceIn(0, nodes.lastIndex)
                    val hi = (lo + 1).coerceAtMost(nodes.lastIndex)
                    val nLo = nodes[lo]
                    val nHi = nodes[hi]
                    val span = (nHi.distM - nLo.distM).coerceAtLeast(0.001f)
                    val t = ((distM - nLo.distM) / span).coerceIn(0f, 1f)
                    var rcX = nLo.roadCenterX + (nHi.roadCenterX - nLo.roadCenterX) * t
                    var sy = nLo.screenY + (nHi.screenY - nLo.screenY) * t
                    val ppm = focalPx / (camZ + distM)
                    if (ppm < 0.8f || sy > h * 1.48f) return false

                    // Shift entity visually onto the parallel road when riding on the alternate fork branch!
                    if (entityBranch != RouteBranch.MAIN && state.activeBranch != RouteBranch.MAIN && entityBranch != state.activeBranch) {
                        val entZ = state.playerZ + distM
                        val f = state.forks.firstOrNull { entZ >= it.startZ && entZ < it.endZ }
                        if (f != null) {
                            val sp = splitEnvelope(entZ, f.startZ, f.endZ)
                            val altDir = if (state.activeBranch == RouteBranch.LEFT) 1f else -1f
                            val activeSpec = if (state.activeBranch == RouteBranch.LEFT) f.left else f.right
                            val altSpec = if (state.activeBranch == RouteBranch.LEFT) f.right else f.left
                            rcX += altDir * 20.5f * sp * ppm
                            sy -= (altSpec.elevOffset - activeSpec.elevOffset) * sp * ppm * 0.45f
                        }
                    }

                    out[0] = rcX
                    out[1] = sy
                    out[2] = ppm
                    return true
                }

                // Persistent skate-style tire skid, wet/ice wake & nitro trail ribbons!
                trailBuffer.drawProjected(
                    scope = this,
                    playerZ = state.playerZ,
                    playerX = state.playerX,
                    focalPx = focalPx,
                    camZ = camZ,
                    sampleRoad = ::sampleRoad
                )

                depthQueue.sortByDescending { it.distM }
                for (item in depthQueue) {
                    when (item) {
                        is DepthItem.Chevron -> drawCornerChevron(item.node.roadCenterX, item.node.screenY, item.node.ppm, item.side, quadPath)
                        is DepthItem.Prop -> {
                            val k = item.kind
                            if (k == RashPropKind.SKYSCRAPER_GLASS || k == RashPropKind.SKYSCRAPER_TOWER ||
                                k == RashPropKind.BUILDING_COMMERCIAL || k == RashPropKind.BUILDING_NEON
                            ) {
                                drawCityFacade2D(
                                    roadCenterX = item.node.roadCenterX,
                                    screenY = item.node.screenY,
                                    ppmBase = item.node.ppm,
                                    side = item.side,
                                    kind = k,
                                    propScale = item.propScale,
                                    segIndex = item.node.segIndex,
                                    isNight = biome.isNight,
                                    wetAsphalt = biome.wetAsphalt,
                                    fogColor = horizonFog,
                                    distM = item.distM,
                                    facadeGlass = facadeGlass,
                                    facadeArtDeco = facadeArtDeco,
                                    facadeCyber = facadeCyber
                                )
                            } else {
                                val propFog = RashAtmosphericOptics.aerialScattering(
                                    distM = item.distM,
                                    startM = 60f,
                                    density = if (biome.isNight) 0.0044f else 0.0038f,
                                    maxFog = 0.72f
                                )
                                drawRoadsidePropMetric(
                                    item.node.roadCenterX, item.node.screenY, item.node.ppm,
                                    item.side, k, item.propScale, item.bbColor, biome.isNight,
                                    segIndex = item.node.segIndex,
                                    rallyPoster = rallyPoster,
                                    highwayPoster = highwayPoster,
                                    tempPath = quadPath,
                                    fogColor = horizonFog,
                                    fogAlpha = propFog
                                )
                            }
                        }
                        is DepthItem.Hazard -> {
                            if (!sampleRoad(item.distM, roadPt, item.hazard.branch)) continue
                            val hzFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 62f,
                                density = if (biome.isNight) 0.0044f else 0.0038f,
                                maxFog = 0.70f
                            )
                            drawRoadHazardMetric(
                                roadPt[0], roadPt[1], roadPt[2], item.hazard, biome.wetAsphalt, state.raceTimeSec,
                                cattleSprite = cattleSprite,
                                pedestrianSprite = pedestrianSprite,
                                dogSprite = dogSprite,
                                landslideSprite = landslideSprite,
                                tempPath = quadPath,
                                envTint = envTint,
                                fogAlpha = hzFog
                            )
                        }
                        is DepthItem.Gantry -> drawHighwayGantryMetric(
                            item.node.roadCenterX, item.node.screenY, item.node.ppm, item.accent, item.checkered
                        )
                        is DepthItem.Car -> {
                            if (!sampleRoad(item.distM, roadPt, item.car.branch)) continue
                            val rcX = roadPt[0]
                            val sy = roadPt[1]
                            val ppm = roadPt[2]
                            val cx = rcX + (item.car.x * MetricDims.ROAD_HALF_W) * ppm
                            val entityFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 62f,
                                density = if (biome.isNight) 0.0044f else 0.0038f,
                                maxFog = 0.72f
                            )
                            if (biome.wetAsphalt && ppm > 5f) {
                                val rCol = when {
                                    item.car.kind == com.satishkumardhule.apexrash.rash.TrafficKind.POLICE -> if (sin(state.raceTimeSec * 12f + item.car.id) > 0f) Color(0x55FF2442) else Color(0x552B8CFF)
                                    item.car.oncoming -> Color(0x55FFF0B8)
                                    else -> Color(0x55FF2E2E)
                                }
                                drawRect(
                                    brush = Brush.verticalGradient(listOf(rCol, Color.Transparent), startY = sy, endY = sy + 2.8f * ppm),
                                    topLeft = Offset(cx - 0.88f * ppm, sy),
                                    size = Size(1.76f * ppm, 2.8f * ppm)
                                )
                            }
                            drawTrafficCarPro(
                                cx, sy, ppm, item.car, biome.isNight, MetricDims.ROAD_HALF_W * ppm,
                                sedanSprite = sedanSprite,
                                suvSprite = suvSprite,
                                truckSprite = truckSprite,
                                reflectionAlpha = reflectionAlpha,
                                timeSec = state.raceTimeSec,
                                tempPath = quadPath,
                                envTint = envTint,
                                fogAlpha = entityFog
                            )
                        }
                        is DepthItem.Rival -> {
                            if (!sampleRoad(item.distM, roadPt, item.rival.branch)) continue
                            val rcX = roadPt[0]
                            val sy = roadPt[1]
                            val ppm = roadPt[2]
                            val cx = rcX + (item.rival.x * MetricDims.ROAD_HALF_W) * ppm
                            val entityFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 62f,
                                density = if (biome.isNight) 0.0044f else 0.0038f,
                                maxFog = 0.70f
                            )
                            if (biome.wetAsphalt && ppm > 5f) {
                                val rCol = if (item.rival.isCop) Color(0x444DABF7) else Color(0x44FF3636)
                                drawRect(
                                    brush = Brush.verticalGradient(listOf(rCol, Color.Transparent), startY = sy, endY = sy + 2.0f * ppm),
                                    topLeft = Offset(cx - 0.36f * ppm, sy),
                                    size = Size(0.72f * ppm, 2.0f * ppm)
                                )
                            }
                            drawRivalBikePro(
                                cx, sy, ppm, item.rival,
                                isTargetLocked = (item.rival.id == lockedLeftId || item.rival.id == lockedRightId),
                                timeSec = state.raceTimeSec,
                                rivalSprite = rivalSprite,
                                copSprite = copSprite,
                                reflectionAlpha = reflectionAlpha,
                                envTint = envTint,
                                fogAlpha = entityFog,
                                actionSprites = actionSprites
                            )
                        }
                    }
                }
            }

            // Dynamic NFS2 Weather Atmosphere (Rain / Alpine Snow / Canyon Dust)
            drawWeatherParticles(w, h, biome.weather, state.playerSpeed, state.playerLean, state.raceTimeSec, state.inTunnel)

            // Dynamic player bike LED headlight cone on night roads & inside dark mountain tunnels
            if (biome.isNight || state.inTunnel) {
                val beamTopY = horizonBaseY + h * 0.05f
                val beamBotY = h * 0.88f
                val beamSpread = w * 0.24f
                val beamCenterX = w * 0.5f + state.playerLean * 34f
                quadPath.reset()
                quadPath.moveTo(beamCenterX - 18f, beamBotY)
                quadPath.lineTo(beamCenterX + 18f, beamBotY)
                quadPath.lineTo(beamCenterX + beamSpread, beamTopY)
                quadPath.lineTo(beamCenterX - beamSpread, beamTopY)
                quadPath.close()
                drawPath(
                    quadPath,
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.65f to Color(0xFFFFF4D2).copy(alpha = if (state.inTunnel) 0.14f else 0.10f),
                        1.0f to Color(0xFFFFF9E6).copy(alpha = if (state.inTunnel) 0.22f else 0.16f),
                        startY = beamTopY,
                        endY = beamBotY
                    )
                )
            }

            // Tunnel dimming vignette when blasting through rock mountain portals
            if (state.inTunnel) {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.58f to Color(0x550C0A08),
                        1.0f to Color(0xBB080705),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = maxOf(w, h) * 0.65f
                    ),
                    size = size
                )
            }

            // Perceptually grounded peripheral optic-flow velocity streaks (keeps center sightline razor clear!)
            drawPeripheralOpticFlow(
                w = w,
                h = h,
                horizonBaseY = horizonBaseY,
                speed = state.playerSpeed,
                isNitro = state.isNitroActive,
                timeSec = state.raceTimeSec,
                calmMult = calmMult,
                sunColor = biome.sunColor
            )

            // Player Bike (3rd-person metric rig) OR First-Person Onboard Cockpit!
            if (isCockpit) {
                drawFirstPersonCockpit(state, playerBike.primaryColor, playerBike.accentColor, quadPath)
            } else {
                val playerPpm = focalPx / camZ
                val suspLiftPx = (state.suspOffset * playerPpm * 0.14f).coerceIn(-6f, 6f)
                // Ground Y already inherits shakeY via horizonBaseY — don't double-apply shakeY or high-freq buzz!
                val playerGroundY = horizonBaseY + camH * playerPpm + suspLiftPx

                // Deep water-puddle splash rooster tails!
                if (state.waterSplashTimer > 0.02f) {
                    val splashA = state.waterSplashTimer.coerceIn(0f, 1f)
                    val cx = w * 0.5f + shakeX * 0.5f
                    for (side in -1..1 step 2) {
                        for (p in 0 until 7) {
                            val fan = 0.25f + p * 0.16f
                            val px = cx + side * (22f + fan * 95f * splashA)
                            val py = playerGroundY - 12f - (1f - fan * 0.5f) * 85f * splashA
                            drawCircle(
                                color = Color(0xFFE0F7FF).copy(alpha = splashA * (0.48f - p * 0.05f)),
                                radius = (12f + p * 7f) * splashA,
                                center = Offset(px, py)
                            )
                        }
                    }
                }

                // Wet rain rear-tire spray roost plumes!
                if (biome.wetAsphalt && state.playerSpeed > 65f && state.playerY <= 0.06f && !state.inTunnel) {
                    val sprayAmt = ((state.playerSpeed - 65f) / 110f).coerceIn(0.2f, 1f)
                    val cx = w * 0.5f + shakeX
                    for (side in -1..1 step 2) {
                        for (p in 0 until 5) {
                            val drift = ((state.raceTimeSec * 6.5f + p * 0.27f) % 1f)
                            val px = cx + side * (16f + drift * 58f) - state.playerLean * 14f
                            val py = playerGroundY - 6f - drift * 42f + (p % 2) * 8f
                            drawCircle(
                                color = Color(0xFFD6F4FF).copy(alpha = (1f - drift) * 0.28f * sprayAmt),
                                radius = 7f + drift * 22f,
                                center = Offset(px, py)
                            )
                        }
                    }
                }

                drawPlayerBikePro(
                    cx = w * 0.5f + shakeX * 0.5f,
                    groundY = playerGroundY,
                    ppm = playerPpm,
                    lean = state.playerLean,
                    playerY = state.playerY,
                    pitch = state.pitch,
                    drafting = state.drafting,
                    tireSlip = state.tireSlip,
                    bikeColor = playerBike.primaryColor,
                    accentColor = playerBike.accentColor,
                    nitro = state.isNitroActive,
                    braking = state.isBraking,
                    crashSpin = if (state.crashTimer > 0f) state.crashSpin else 0f,
                    attackAnim = state.attackAnim,
                    attackSide = state.attackSide,
                    attackIsKick = state.attackIsKick,
                    weapon = state.equippedWeapon,
                    timeSec = state.raceTimeSec,
                    playerSprite = playerSprite,
                    reflectionAlpha = reflectionAlpha,
                    tempPath = quadPath,
                    envTint = envTint,
                    actionSprites = actionSprites,
                    crashTimer = state.crashTimer,
                    crashDuration = 1.28f,
                    fallDir = if (state.playerX >= 0f) -1f else 1f,
                    shiftFlash = state.shiftFlash,
                    invulnTimer = state.invulnTimer,
                    bikeSpec = playerBike
                )
            }

            // Android 13+ (API 33+) AGSL True Inverse-Perspective Asphalt Grain + Schlick Fresnel Puddle BRDF
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.inTunnel && !state.calmMode) {
                val sh = shimmerHandle.shader
                val br = shimmerHandle.brush
                if (sh != null && br != null) {
                    sh.setFloatUniform("uRes", w, h)
                    sh.setFloatUniform("uTime", state.raceTimeSec)
                    sh.setFloatUniform("uHorizonY", horizonRatio)
                    sh.setFloatUniform("uPlayerX", state.playerX)
                    sh.setFloatUniform("uPlayerZ", state.playerZ)
                    sh.setFloatUniform("uStrength", if (biome.wetAsphalt) 1.0f else if (isSnowTrack) 0.78f else 0.34f)
                    sh.setFloatUniform("uIsCold", if (isColdOrWet) 1.0f else 0.0f)
                    sh.setFloatUniform("uSunColor", biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
                    sh.setFloatUniform("uHorizonColor", horizonFog.red, horizonFog.green, horizonFog.blue)
                    sh.setFloatUniform("uSpeed", state.playerSpeed)
                    drawRect(brush = br, size = size)
                }
            }

            // Gentle cinematic photographic lens vignette unifying sky, skyline, road & foreground bike
            if (!state.calmMode) {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1.0f to Color(0x4205080F),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = maxOf(w, h) * 0.74f
                    ),
                    size = size
                )
            }

            // Signature frosted-glass corner dendrites, ice cracks & floating crystalline bubbles (cold/wet tracks only)
            if (frostIntensity > 0.02f && !state.calmMode) {
                drawFrostedFrame(
                    cache = frostCache,
                    w = w,
                    h = h,
                    intensity = frostIntensity,
                    timeSec = state.raceTimeSec,
                    tint = Color(0xFFC2EFFF)
                )
            }

            // Metallic Sparks Burst FX
            for (sp in state.sparks) {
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

            // Police siren red/blue edge pulse
            if (state.bustMeter > 0.05f) {
                val redPulse = sin(state.raceTimeSec * 14f) > 0f
                val sirenCol = if (redPulse) Color(0xFFFF2E4C) else Color(0xFF2980FF)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to sirenCol.copy(alpha = 0.34f * state.bustMeter * calmMult),
                        0.24f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1f to sirenCol.copy(alpha = 0.34f * state.bustMeter * calmMult)
                    ),
                    size = size
                )
            }

            // Directional Left / Right flanking threat chevrons (zero-alloc path reuse)
            val threatY = h * 0.64f
            if (state.threatLeft > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 16f)
                val alpha = (state.threatLeft * pulse).coerceIn(0f, 0.92f)
                val col = if (state.threatLeft > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                quadPath.reset()
                quadPath.moveTo(34f, threatY - 22f)
                quadPath.lineTo(14f, threatY)
                quadPath.lineTo(34f, threatY + 22f)
                drawPath(quadPath, color = col.copy(alpha = alpha), style = Stroke(width = 5f, cap = StrokeCap.Round))
            }
            if (state.threatRight > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 16f)
                val alpha = (state.threatRight * pulse).coerceIn(0f, 0.92f)
                val col = if (state.threatRight > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                quadPath.reset()
                quadPath.moveTo(w - 34f, threatY - 22f)
                quadPath.lineTo(w - 14f, threatY)
                quadPath.lineTo(w - 34f, threatY + 22f)
                drawPath(quadPath, color = col.copy(alpha = alpha), style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            // Low-HP crimson heartbeat edge vignette
            val hpFrac = state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)
            if (hpFrac < 0.35f) {
                val pulse = 0.45f + 0.55f * ((sin(state.raceTimeSec * 7.5f) + 1f) * 0.5f)
                val vigAlpha = ((0.35f - hpFrac) / 0.35f) * 0.36f * pulse * calmMult
                drawRect(
                    brush = Brush.radialGradient(
                        0.45f to Color.Transparent,
                        1.0f to Color(0xFFFF1E2D).copy(alpha = vigAlpha),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = maxOf(w, h) * 0.68f
                    ),
                    size = size
                )
            }

            // Monsoon lightning sky illumination (suppressed in Calm Mode)
            if (state.lightningFlash > 0.01f && !state.calmMode) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color(0xFFD6EEFF).copy(alpha = state.lightningFlash * 0.42f),
                        0.5f to Color(0xFFB3E0FF).copy(alpha = state.lightningFlash * 0.18f),
                        1f to Color.Transparent
                    ),
                    size = size
                )
            }

            // Police chopper sweeping volumetric searchlight beam during high heat chases (2+ stars)
            drawChopperSpotlight(
                w = w,
                h = h,
                horizonBaseY = horizonBaseY,
                chopperSearchX = state.chopperSearchX,
                heatStars = state.heatStars,
                timeSec = state.raceTimeSec,
                tempPath = quadPath
            )

            // Flying asphalt debris & hot fairing chunks bursting across screen on high-side falls
            drawAsphaltDebris(
                w = w,
                h = h,
                crashTimer = state.crashTimer,
                crashDuration = 1.28f,
                timeSec = state.raceTimeSec,
                calmMult = calmMult
            )

            // Rain / puddle water beads clinging to the helmet visor and drifting outward from airflow
            drawVisorWaterDroplets(
                w = w,
                h = h,
                splashTimer = state.waterSplashTimer,
                isRaining = biome.weather == com.satishkumardhule.apexrash.rash.RashWeather.RAIN,
                speed = state.playerSpeed,
                timeSec = state.raceTimeSec
            )

            // Progressive shattered helmet-visor cracks triggered by falls & low integrity!
            val hpLossFrac = (1f - state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            val crashCrackBoost = if (state.crashTimer > 0f) (0.58f + (state.crashTimer / 1.28f) * 0.42f) else 0f
            val crackSeverity = maxOf(hpLossFrac * 0.92f, crashCrackBoost).coerceIn(0f, 1f)
            if (crackSeverity > 0.08f && !state.calmMode) {
                drawVisorCracks(
                    cache = visorCrackCache,
                    w = w,
                    h = h,
                    severity = crackSeverity,
                    impactFlash = (state.shakeAmp * 1.4f).coerceIn(0f, 1f)
                )
            }

            // Burnout-style subtle chromatic lens-split edge bars on heavy impacts
            if (!state.calmMode && (state.crashTimer > 0.85f || state.shakeAmp > 0.35f)) {
                val splitAmt = maxOf((state.crashTimer - 0.85f) / 0.43f, (state.shakeAmp - 0.35f) / 0.45f).coerceIn(0f, 1f)
                drawCrashChromaticSplit(w, h, splitAmt)
            }

            // Dramatic widescreen cinema letterbox bars & focus wash during bullet-time slo-mo moments!
            if (!state.calmMode && state.slowMoTimer > 0.02f) {
                drawSlowMoCinemaBars(w, h, state.slowMoTimer)
            }

            if (state.flashAlpha > 0.01f) {
                drawRect(color = state.flashColor.copy(alpha = (state.flashAlpha * calmMult).coerceIn(0f, 0.22f)), size = size)
            }
        }
    }
}
