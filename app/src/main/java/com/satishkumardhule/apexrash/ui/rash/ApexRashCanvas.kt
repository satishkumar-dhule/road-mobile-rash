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
import com.satishkumardhule.apexrash.rash.TrafficCar
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.rash.RashRegionPacks
import com.satishkumardhule.apexrash.rash.toPropKind
import com.satishkumardhule.apexrash.rash.ChevronStyle
import com.satishkumardhule.apexrash.rash.GantrySignStyle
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
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawSlowMoCinemaBars
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorCracks
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashVisorImpactFX.drawVisorWaterDroplets
import com.satishkumardhule.apexrash.ui.rash.canvas2d.VisorCrackCache
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawCityFacade2D
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawFrostedFrame
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Decode opaque 3-channel nodpi JPEGs (skyboxes, posters, skyscraper facades) as RGB_565
// to halve texture RAM. NEVER use this helper for transparent PNG sprites!
private fun decodeOpaqueRgb565(res: Resources, resId: Int): ImageBitmap {
    val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.RGB_565
        inScaled = false
    }
    return BitmapFactory.decodeResource(res, resId, opts)?.asImageBitmap()
        ?: ImageBitmap.imageResource(res, resId)
}

private const val DEPTH_PROP = 0
private const val DEPTH_CHEVRON = 1
private const val DEPTH_GANTRY = 2
private const val DEPTH_CAR = 3
private const val DEPTH_RIVAL = 4
private const val DEPTH_HAZARD = 5
private const val DEPTH_PICKUP = 6

private class MetricNode {
    var segIndex: Int = 0
    var distM: Float = 0f
    var zRel: Float = 0f
    var roadCenterX: Float = 0f
    var screenY: Float = 0f
    var roadHalfW: Float = 0f
    var ppm: Float = 0f

    fun set(
        segIndex: Int,
        distM: Float,
        zRel: Float,
        roadCenterX: Float,
        screenY: Float,
        roadHalfW: Float,
        ppm: Float
    ) {
        this.segIndex = segIndex
        this.distM = distM
        this.zRel = zRel
        this.roadCenterX = roadCenterX
        this.screenY = screenY
        this.roadHalfW = roadHalfW
        this.ppm = ppm
    }
}

private class MetricNodePool(initialCap: Int = 64) {
    private val items = ArrayList<MetricNode>(initialCap)
    var count: Int = 0
        private set

    val lastIndex: Int get() = count - 1

    fun clear() {
        count = 0
    }

    fun get(index: Int): MetricNode = items[index]

    fun add(
        segIndex: Int,
        distM: Float,
        zRel: Float,
        roadCenterX: Float,
        screenY: Float,
        roadHalfW: Float,
        ppm: Float
    ) {
        val node = if (count < items.size) {
            items[count]
        } else {
            MetricNode().also { items.add(it) }
        }
        node.set(segIndex, distM, zRel, roadCenterX, screenY, roadHalfW, ppm)
        count++
    }
}

private class DepthSlot {
    var distM: Float = 0f
    var kind: Int = 0
    var node: MetricNode? = null
    var side: Int = 0
    var propKind: RashPropKind = RashPropKind.NONE
    var propScale: Float = 1f
    var accent: Color = Color.Unspecified
    var checkered: Boolean = false
    var car: TrafficCar? = null
    var rival: RivalRider? = null
    var hazard: RoadHazard? = null
    var pickup: NitroPickup? = null
}

private class DepthQueue(initialCap: Int = 128) {
    private val slots = ArrayList<DepthSlot>(initialCap)
    var count: Int = 0
        private set

    fun clear() {
        count = 0
    }

    fun get(index: Int): DepthSlot = slots[index]

    private fun acquire(): DepthSlot {
        val slot = if (count < slots.size) {
            slots[count]
        } else {
            DepthSlot().also { slots.add(it) }
        }
        count++
        return slot
    }

    fun addProp(distM: Float, node: MetricNode, side: Int, kind: RashPropKind, propScale: Float, bbColor: Color) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_PROP; s.node = node; s.side = side
        s.propKind = kind; s.propScale = propScale; s.accent = bbColor
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addChevron(distM: Float, node: MetricNode, side: Int) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_CHEVRON; s.node = node; s.side = side
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addGantry(distM: Float, node: MetricNode, accent: Color, checkered: Boolean) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_GANTRY; s.node = node; s.accent = accent; s.checkered = checkered
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addCar(distM: Float, car: TrafficCar) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_CAR; s.car = car
        s.node = null; s.rival = null; s.hazard = null
    }

    fun addRival(distM: Float, rival: RivalRider) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_RIVAL; s.rival = rival
        s.node = null; s.car = null; s.hazard = null
    }

    fun addHazard(distM: Float, hazard: RoadHazard) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_HAZARD; s.hazard = hazard
        s.node = null; s.car = null; s.rival = null; s.pickup = null
    }

    fun addPickup(distM: Float, pickup: NitroPickup) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_PICKUP; s.pickup = pickup
        s.node = null; s.car = null; s.rival = null; s.hazard = null
    }

    // In-place insertion sort descending by distM (zero allocations; fast on ~50-100 slots)
    fun sortDescending() {
        for (i in 1 until count) {
            val key = slots[i]
            val keyDist = key.distM
            var j = i - 1
            while (j >= 0 && slots[j].distM < keyDist) {
                slots[j + 1] = slots[j]
                j--
            }
            slots[j + 1] = key
        }
    }
}

private class CanvasScreenCache {
    val threatStroke = Stroke(width = 5f, cap = StrokeCap.Round)
    val wetReflPoliceRed = Brush.verticalGradient(listOf(Color(0x55FF2442), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflPoliceBlue = Brush.verticalGradient(listOf(Color(0x552B8CFF), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflOncoming = Brush.verticalGradient(listOf(Color(0x78FFF4C8), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflCarTail = Brush.verticalGradient(listOf(Color(0x55FF2E2E), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflCopBike = Brush.verticalGradient(listOf(Color(0x444DABF7), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflRivalBike = Brush.verticalGradient(listOf(Color(0x44FF3636), Color.Transparent), startY = 0f, endY = 1f)
    val sirenRedBrush = Brush.horizontalGradient(
        0f to Color(0xFFFF2E4C),
        0.24f to Color.Transparent,
        0.76f to Color.Transparent,
        1f to Color(0xFFFF2E4C)
    )
    val sirenBlueBrush = Brush.horizontalGradient(
        0f to Color(0xFF2980FF),
        0.24f to Color.Transparent,
        0.76f to Color.Transparent,
        1f to Color(0xFF2980FF)
    )
    val lightningBrush = Brush.verticalGradient(
        0f to Color(0xFFD6EEFF),
        0.5f to Color(0x6EB3E0FF),
        1f to Color.Transparent
    )
    val headlightNightBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.65f to Color(0xFFFFF4D2).copy(alpha = 0.10f),
        1.0f to Color(0xFFFFF9E6).copy(alpha = 0.16f),
        startY = 0f,
        endY = 1f
    )
    val headlightTunnelBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.65f to Color(0xFFFFF4D2).copy(alpha = 0.14f),
        1.0f to Color(0xFFFFF9E6).copy(alpha = 0.22f),
        startY = 0f,
        endY = 1f
    )

    private var lastW = -1f
    private var lastH = -1f
    var tunnelVignette: Brush? = null
        private set
    var lensVignette: Brush? = null
        private set
    var lowHpVignette: Brush? = null
        private set

    fun ensureSizeBrushes(w: Float, h: Float) {
        if (w == lastW && h == lastH) return
        lastW = w
        lastH = h
        val center = Offset(w * 0.5f, h * 0.48f)
        val maxDim = maxOf(w, h)
        tunnelVignette = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.58f to Color(0x550C0A08),
            1.0f to Color(0xBB080705),
            center = center,
            radius = maxDim * 0.65f
        )
        lensVignette = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.62f to Color.Transparent,
            1.0f to Color(0x4205080F),
            center = center,
            radius = maxDim * 0.74f
        )
        lowHpVignette = Brush.radialGradient(
            0.45f to Color.Transparent,
            1.0f to Color(0xFFFF1E2D),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxDim * 0.68f
        )
    }
}

private fun findForkAt(forks: List<RouteForkZone>, z: Float): RouteForkZone? {
    for (i in 0 until forks.size) {
        val f = forks[i]
        if (z >= f.startZ && z < f.endZ) return f
    }
    return null
}

private fun findApproachFork(forks: List<RouteForkZone>, segLen: Float, segIndex: Int): RouteForkZone? {
    for (i in 0 until forks.size) {
        val f = forks[i]
        if ((f.startZ / segLen).toInt() - 2 == segIndex) return f
    }
    return null
}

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
    val regionPack = remember(track.index) { RashRegionPacks.forTrack(track) }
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
                bitmap = skyBitmap,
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
            // Subtle natural atmospheric depth vignette preserving each biome's real skybox colors
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x420A0D12),
                            0.42f to Color.Transparent,
                            0.82f to Color.Transparent,
                            1.0f to Color(0x5212161C)
                        )
                    )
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

            // Hoist per-frame road-band & biome invariants outside the 50-segment loop
            val segLen = RashCatalog.segmentLengthMeters
            val fogDensityRoad = if (biome.isNight) 0.0042f else 0.0036f
            val fogDensityEntity = if (biome.isNight) 0.0044f else 0.0038f
            val groundOddCol = lerp(Color(0xFF15191F), Color(0xFF1D2229), 0.55f)
            val cyberRoadA = lerp(biome.roadA, Color(0xFF1E2228), 0.58f)
            val cyberRoadB = lerp(biome.roadB, Color(0xFF262B32), 0.58f)
            val roadOddCol = lerp(cyberRoadA, cyberRoadB, if (qualityTier.enableAgslRoadPbr) 0.25f else 0.50f)
            val bridgeWaterEven = Color(0xFF132638)
            val bridgeWaterOdd = Color(0xFF0E1D2C)
            val bridgeVoidEven = Color(0xFF12161C)
            val bridgeVoidOdd = Color(0xFF0D1015)
            val tunnelRoadEven = Color(0xFF1C1F25)
            val tunnelRoadOdd = Color(0xFF16191E)
            val bridgeRoadEven = Color(0xFF262B33)
            val bridgeRoadOdd = Color(0xFF1E2229)
            val urbanCurbEven = Color(0xFFD5DCE4).copy(alpha = 0.72f)
            val urbanCurbOdd = Color(0xFFC43E3E).copy(alpha = 0.72f)
            val shoulderBridgeCol = Color(0xFF282E37)
            val shoulderDirtCol = lerp(Color(0xFF2D2A26), Color(0xFF4F4032), track.dirtAmount * 0.65f)
            val shoulderEvenCol = Color(0xFF22262B)
            val shoulderOddCol = Color(0xFF1B1F24)
            val shoulderMeters = if (isUrbanTrack) 9.8f else 8.9f
            val hasDirtWash = track.dirtAmount > 0.30f
            val dirtWashBaseAlpha = 0.10f + track.dirtAmount * 0.10f
            val gutterBaseAlpha = if (biome.isNight) 0.36f else 0.26f
            val spMeters = if (biome.wetAsphalt) 4.2f else 2.6f
            val spColor = Color(0xFFDDE6F0).copy(alpha = if (biome.wetAsphalt) 0.11f else 0.05f)
            val wetGlintColor = Color(0xFFFFD8A6).copy(alpha = 0.18f)
            val baseCenterColor = if (track.usesWhiteCenterline) Color(0xFFE6ECF2) else Color(0xFFE5B23A)
            val isLht = track.isLeftHandTraffic
            val railBridgeCol = Color(0xFF56606E)
            val railEvenCol = Color(0xFF47505C)
            val railOddCol = Color(0xFF39414B)
            val railHiBaseCol = Color(0xFFC5CFD9)
            val postBaseCol = Color(0xFF2E353F)
            val oceanEvenCol = Color(0xFF162C40)
            val oceanOddCol = Color(0xFF102233)
            val isMainBranch = state.activeBranch == RouteBranch.MAIN
            val isLeftBranch = state.activeBranch == RouteBranch.LEFT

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
                    val far = nodes.get(i)
                    val near = nodes.get(i - 1)
                    if (near.screenY <= far.screenY + 0.15f) continue

                    val seg = segments[far.segIndex]
                    val farZ = far.segIndex * segLen
                    val segFork = if (hasForks) findForkAt(forks, farZ) else null
                    val segBranchSpec: RouteBranchSpec? = if (segFork != null && !isMainBranch) {
                        if (isLeftBranch) segFork.left else segFork.right
                    } else null
                    val segInTunnel = seg.inTunnel || (segBranchSpec?.inTunnel == true)
                    val segOnBridge = !segInTunnel && (seg.onBridge || (segBranchSpec?.onBridge == true))
                    val segDirt = (track.dirtAmount + (segBranchSpec?.extraDirt ?: 0f)).coerceIn(0f, 1f)

                    val bandEven = (far.segIndex / 2) % 2 == 0
                    // Exponential Beer-Lambert aerial perspective fog (keeps foreground crisp, scatters horizon softly)
                    val segFog = RashAtmosphericOptics.aerialScattering(
                        distM = far.distM,
                        startM = 95f,
                        density = fogDensityRoad,
                        maxFog = 0.68f
                    )
                    val rawGroundColor = when {
                        segOnBridge && biome.hasOceanLeft -> if (bandEven) bridgeWaterEven else bridgeWaterOdd
                        segOnBridge -> if (bandEven) bridgeVoidEven else bridgeVoidOdd
                        bandEven -> Color(0xFF070514)
                        else -> groundOddCol
                    }
                    val rawRoadColor = when {
                        segInTunnel -> if (bandEven) tunnelRoadEven else tunnelRoadOdd
                        segOnBridge -> if (bandEven) bridgeRoadEven else bridgeRoadOdd
                        bandEven -> cyberRoadA
                        else -> roadOddCol
                    }
                    val rawRumbleColor = if (bandEven) urbanCurbEven else urbanCurbOdd
                    val groundColor = if (segFog > 0f && !segInTunnel) lerp(rawGroundColor, horizonFog, segFog) else rawGroundColor
                    val roadColor = if (segFog > 0f && !segInTunnel) lerp(rawRoadColor, horizonFog, segFog * 0.88f) else rawRoadColor
                    val rumbleColor = if (segFog > 0f && !segInTunnel) lerp(rawRumbleColor, horizonFog, segFog * 0.7f) else rawRumbleColor
                    val paintFade = (1f - segFog * 0.62f).coerceIn(0.24f, 1f)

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

                    // Multi-beveled metallic steel W-beam guardrails (cast shadow + dark steel underside + specular top bevel)
                    val gOffFar = MetricDims.RAIL_OFFSET_X * far.ppm
                    val gOffNear = MetricDims.RAIL_OFFSET_X * near.ppm
                    val railH = if (segOnBridge) 1.35f else MetricDims.RAIL_HEIGHT
                    val gHFar = railH * far.ppm
                    val gHNear = railH * near.ppm
                    val rawRailCol = if (segOnBridge) railBridgeCol else if (bandEven) railEvenCol else railOddCol
                    val railCol = if (segFog > 0f && !segInTunnel) lerp(rawRailCol, horizonFog, segFog) else rawRailCol
                    val railHiCol = (if (segFog > 0f && !segInTunnel) lerp(railHiBaseCol, horizonFog, segFog) else railHiBaseCol).copy(alpha = 0.72f * paintFade)
                    val postCol = if (segFog > 0f && !segInTunnel) lerp(postBaseCol, horizonFog, segFog) else postBaseCol
                    val railShadowCol = Color.Black.copy(alpha = 0.24f * paintFade)
                    val railStroke = (0.28f * near.ppm).coerceIn(1.4f, 10f)
                    val hiStroke = (0.09f * near.ppm).coerceIn(0.8f, 3.2f)
                    val postStroke = (0.16f * far.ppm).coerceIn(1f, 5.5f)
                    for (side in -1..1 step 2) {
                        val fx = far.roadCenterX + side * gOffFar
                        val nx = near.roadCenterX + side * gOffNear
                        val reflectorCol = if (side < 0) Color(0xFFE5B23A) else Color(0xFFDCE6F2)
                        drawLine(railShadowCol, Offset(fx - side * 0.2f * far.ppm, far.screenY), Offset(nx - side * 0.2f * near.ppm, near.screenY), strokeWidth = railStroke * 0.9f)
                        if (far.segIndex % 2 == 0) {
                            drawLine(postCol, Offset(fx, far.screenY), Offset(fx, far.screenY - gHFar * 1.12f), strokeWidth = postStroke)
                            drawCircle(reflectorCol.copy(alpha = 0.72f * paintFade), (0.16f * far.ppm).coerceIn(1.2f, 3.8f), Offset(fx, far.screenY - gHFar * 1.12f))
                        }
                        drawLine(railCol, Offset(fx, far.screenY - gHFar), Offset(nx, near.screenY - gHNear), strokeWidth = railStroke)
                        drawLine(railHiCol, Offset(fx, far.screenY - gHFar - hiStroke), Offset(nx, near.screenY - gHNear - hiStroke), strokeWidth = hiStroke)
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
                            val lampR = (0.85f * far.ppm).coerceAtLeast(1.5f)
                            val lampCol = Color(0xFFFFC15A).copy(alpha = 0.65f)
                            drawCircle(lampCol, lampR, Offset(far.roadCenterX - 3.6f * far.ppm, tTopF + 0.5f * far.ppm))
                            drawCircle(lampCol, lampR, Offset(far.roadCenterX + 3.6f * far.ppm, tTopF + 0.5f * far.ppm))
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

                // Soft atmospheric mist along distant horizon vanishing point (matches Mie horizon scattering)
                drawHorizonVeil(
                    w = w,
                    horizonBaseY = horizonBaseY,
                    h = h,
                    horizonFog = horizonFog,
                    sunColor = biome.sunColor,
                    isNight = biome.isNight
                )

                // PASS 2B (PRE-ENTITY): True inverse-perspective AGSL asphalt PBR, tar seams,
                // rubbered lane grooves & Schlick Fresnel puddle sheen — drawn STRICTLY BENEATH
                // trails, shadows, cars, rivals, and the player bike so glare never bleeds onto sprites!
                if (qualityTier.enableAgslRoadPbr && !state.inTunnel) {
                    val sh = roadPbrHandle.shader
                    val br = roadPbrHandle.brush
                    if (sh != null && br != null) {
                        sh.setFloatUniform("uRes", w, h)
                        sh.setFloatUniform("uTime", state.raceTimeSec)
                        sh.setFloatUniform("uHorizonY", horizonRatio)
                        sh.setFloatUniform("uPlayerX", state.playerX)
                        sh.setFloatUniform("uPlayerZ", state.playerZ)
                        sh.setFloatUniform("uWetness", when {
                            biome.wetAsphalt -> 1.0f
                            isSnowTrack -> 0.72f
                            biome.isNight && isUrbanTrack -> 0.48f
                            else -> 0.22f
                        })
                        sh.setFloatUniform("uIsCold", if (isColdOrWet) 1.0f else 0.0f)
                        sh.setFloatUniform("uIsNight", if (biome.isNight) 1.0f else 0.0f)
                        sh.setFloatUniform("uCurveBias", curCurve.coerceIn(-1.5f, 1.5f))
                        sh.setFloatUniform("uSunAzimuth", (state.skyOffset * 0.65f).coerceIn(-1.0f, 1.0f))
                        sh.setFloatUniform("uSunColor", biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
                        sh.setFloatUniform("uHorizonColor", horizonFog.red, horizonFog.green, horizonFog.blue)
                        sh.setFloatUniform("uSpeed", state.playerSpeed)
                        drawRect(
                            brush = br,
                            topLeft = Offset(-120f, horizonBaseY),
                            size = Size(w + 240f, h - horizonBaseY + 160f)
                        )
                    }
                }

                // Queue ALL traffic, rivals & live hazards at exact fractional Z distance!
                val traffic = state.traffic
                for (ti in 0 until traffic.size) {
                    val car = traffic[ti]
                    val distM = car.z - state.playerZ
                    if (distM in 0.5f..540f) depthQueue.addCar(distM, car)
                }
                val rivals = state.rivals
                for (ri in 0 until rivals.size) {
                    val rival = rivals[ri]
                    val distM = rival.z - state.playerZ
                    if (distM in 0.5f..520f) depthQueue.addRival(distM, rival)
                }
                val hazards = state.hazards
                for (hi in 0 until hazards.size) {
                    val hz = hazards[hi]
                    val distM = hz.z - state.playerZ
                    if (distM in 0.6f..460f) depthQueue.addHazard(distM, hz)
                }
                val pickups = state.nitroPickups
                for (pi in 0 until pickups.size) {
                    val pk = pickups[pi]
                    val distM = pk.z - state.playerZ
                    if (!pk.collected && distM in 0.6f..420f) depthQueue.addPickup(distM, pk)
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
                            val chevronColor = when (regionPack.chevronStyle) {
                                com.satishkumardhule.apexrash.rash.ChevronStyle.US -> Color(0xFFFFD60A)
                                com.satishkumardhule.apexrash.rash.ChevronStyle.EU -> Color(0xFFFFF2A8)
                                com.satishkumardhule.apexrash.rash.ChevronStyle.INDIA -> Color(0xFFFFD54F)
                                com.satishkumardhule.apexrash.rash.ChevronStyle.ASIA -> Color(0xFFFFE082)
                                com.satishkumardhule.apexrash.rash.ChevronStyle.AU -> Color(0xFFFFF176)
                            }
                            drawCornerChevron(node.roadCenterX, node.screenY, node.ppm, item.side, tempPath = quadPath, accent = chevronColor)
                        }
                        DEPTH_PROP -> {
                            val node = item.node ?: continue
                            var k = item.propKind
                            // Preserve the side-specific pack identity if a generic tree placeholder reaches rendering.
                            val sideFlora = if (item.side < 0) regionPack.floraLeft else regionPack.floraRight
                            k = when (k) {
                                RashPropKind.CACTUS, RashPropKind.PALM, RashPropKind.PINE -> sideFlora.toPropKind()
                                RashPropKind.ROCK -> when (sideFlora) {
                                    com.satishkumardhule.apexrash.rash.FloraStyle.KARST,
                                    com.satishkumardhule.apexrash.rash.FloraStyle.BASALT,
                                    com.satishkumardhule.apexrash.rash.FloraStyle.SALTBUSH -> sideFlora.toPropKind()
                                    else -> k
                                }
                                else -> k
                            }
                            if (k == RashPropKind.SKYSCRAPER_GLASS || k == RashPropKind.SKYSCRAPER_TOWER ||
                                k == RashPropKind.BUILDING_COMMERCIAL || k == RashPropKind.BUILDING_NEON
                            ) {
                                drawCityFacade2D(
                                    roadCenterX = node.roadCenterX,
                                    screenY = node.screenY,
                                    ppmBase = node.ppm,
                                    side = item.side,
                                    kind = k,
                                    propScale = item.propScale,
                                    segIndex = node.segIndex,
                                    isNight = biome.isNight,
                                    wetAsphalt = biome.wetAsphalt,
                                    fogColor = horizonFog,
                                    distM = item.distM,
                                    facadeGlass = facadeGlass,
                                    facadeArtDeco = facadeArtDeco
                                )
                            } else {
                                val propFog = RashAtmosphericOptics.aerialScattering(
                                    distM = item.distM,
                                    startM = 60f,
                                    density = fogDensityEntity,
                                    maxFog = 0.72f
                                )
                                drawRoadsidePropMetric(
                                    node.roadCenterX, node.screenY, node.ppm,
                                    item.side, k, item.propScale, item.accent, biome.isNight,
                                    segIndex = node.segIndex,
                                    rallyPoster = rallyPoster,
                                    highwayPoster = highwayPoster,
                                    tempPath = quadPath,
                                    fogColor = horizonFog,
                                    fogAlpha = propFog,
                                    allowIndianPosters = regionPack.allowIndianAssets,
                                    worldRegion = track.worldRegion
                                )
                            }
                        }
                        DEPTH_HAZARD -> {
                            val hz = item.hazard ?: continue
                            if (!sampleRoad(item.distM, roadPt, hz.branch)) continue
                            val hzFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 62f,
                                density = fogDensityEntity,
                                maxFog = 0.70f
                            )
                            drawRoadHazardMetric(
                                roadPt[0], roadPt[1], roadPt[2], hz, biome.wetAsphalt, state.raceTimeSec,
                                cattleSprite = cattleSprite,
                                pedestrianSprite = pedestrianSprite,
                                dogSprite = dogSprite,
                                landslideSprite = landslideSprite,
                                tempPath = quadPath,
                                envTint = envTint,
                                fogAlpha = hzFog,
                                allowCattle = regionPack.wildlifeKinds.contains(com.satishkumardhule.apexrash.rash.RoadHazardKind.CATTLE),
                                allowDog = regionPack.wildlifeKinds.contains(com.satishkumardhule.apexrash.rash.RoadHazardKind.DOG_PACK),
                                barrierStyle = regionPack.barrierStyle
                            )
                        }
                        DEPTH_PICKUP -> {
                            val pk = item.pickup ?: continue
                            if (!sampleRoad(item.distM, roadPt, pk.branch)) continue
                            val pkPpm = roadPt[2]
                            val pkX = roadPt[0] + pk.x * (MetricDims.ROAD_HALF_W * pkPpm)
                            val pkGroundY = roadPt[1]
                            val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 8f + pk.id)
                            val bob = sin(state.raceTimeSec * 5.2f + pk.id * 1.3f) * (0.24f * pkPpm)
                            val cellH = (1.55f * pkPpm).coerceIn(8f, 125f)
                            val cellW = (0.76f * pkPpm).coerceIn(4f, 58f)
                            val cy = pkGroundY - cellH * 0.72f - bob

                            // Grounded contact shadow & subtle amber/steel beacon so N2O canisters read cleanly at speed
                            drawOval(
                                color = Color.Black.copy(alpha = 0.45f),
                                topLeft = Offset(pkX - cellW * 0.95f, pkGroundY - cellW * 0.24f),
                                size = Size(cellW * 1.9f, cellW * 0.48f)
                            )
                            drawOval(
                                color = Color(0xFF53A9DB).copy(alpha = (0.38f + 0.30f * pulse).coerceIn(0f, 0.8f)),
                                topLeft = Offset(pkX - cellW * 1.25f, pkGroundY - cellW * 0.30f),
                                size = Size(cellW * 2.5f, cellW * 0.60f),
                                style = Stroke(width = (pkPpm * 0.12f).coerceIn(1.4f, 4.2f))
                            )
                            // Industrial anodized steel N2O bottle with brass valve cap
                            drawRoundRect(
                                color = Color(0xFF1A2530),
                                topLeft = Offset(pkX - cellW * 0.5f, cy - cellH * 0.5f),
                                size = Size(cellW, cellH),
                                cornerRadius = CornerRadius(cellW * 0.32f, cellW * 0.32f)
                            )
                            drawRoundRect(
                                color = Color(0xFF367FA8),
                                topLeft = Offset(pkX - cellW * 0.38f, cy - cellH * 0.30f),
                                size = Size(cellW * 0.76f, cellH * 0.60f),
                                cornerRadius = CornerRadius(cellW * 0.22f, cellW * 0.22f)
                            )
                            // Metallic specular highlight strip
                            drawLine(
                                color = Color.White.copy(alpha = 0.72f),
                                start = Offset(pkX - cellW * 0.18f, cy - cellH * 0.24f),
                                end = Offset(pkX - cellW * 0.18f, cy + cellH * 0.24f),
                                strokeWidth = (cellW * 0.12f).coerceIn(1.2f, 4.0f),
                                cap = StrokeCap.Round
                            )
                            // Brass top valve & gunmetal base collar
                            drawRoundRect(
                                color = Color(0xFFE5B23A),
                                topLeft = Offset(pkX - cellW * 0.42f, cy - cellH * 0.55f),
                                size = Size(cellW * 0.84f, (cellH * 0.15f).coerceAtLeast(2f)),
                                cornerRadius = CornerRadius(cellW * 0.18f, cellW * 0.18f)
                            )
                            drawRoundRect(
                                color = Color(0xFF64748B),
                                topLeft = Offset(pkX - cellW * 0.50f, cy + cellH * 0.38f),
                                size = Size(cellW * 1.0f, (cellH * 0.14f).coerceAtLeast(2f)),
                                cornerRadius = CornerRadius(cellW * 0.18f, cellW * 0.18f)
                            )
                        }
                        DEPTH_GANTRY -> {
                            val node = item.node ?: continue
                            drawHighwayGantryMetric(
                                roadCenterX = node.roadCenterX,
                                screenY = node.screenY,
                                ppm = node.ppm,
                                accent = item.accent,
                                checkered = item.checkered,
                                routeCode = ((track.index * 7 + node.segIndex) % 999).toString(),
                                gantryStyle = regionPack.gantryStyle,
                                routeCodePrefix = regionPack.routeCodePrefix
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
                                startM = 62f,
                                density = fogDensityEntity,
                                maxFog = 0.72f
                            )
                            if (biome.wetAsphalt && (if (car.oncoming) ppm > 2.5f else ppm > 5f)) {
                                val rBrush = when {
                                    car.kind == TrafficKind.POLICE -> if (sin(state.raceTimeSec * 12f + car.id) > 0f) screenCache.wetReflPoliceRed else screenCache.wetReflPoliceBlue
                                    car.oncoming -> screenCache.wetReflOncoming
                                    else -> screenCache.wetReflCarTail
                                }
                                val rH = (if (car.oncoming) 3.8f else 2.8f) * ppm
                                withTransform({
                                    translate(left = 0f, top = sy)
                                    scale(scaleX = 1f, scaleY = rH, pivot = Offset.Zero)
                                }) {
                                    drawRect(
                                        brush = rBrush,
                                        topLeft = Offset(cx - 0.88f * ppm, 0f),
                                        size = Size(1.76f * ppm, 1f)
                                    )
                                }
                            }
                            val sameBranch = car.branch == RouteBranch.MAIN || isMainBranch || car.branch == state.activeBranch
                            drawTrafficCarPro(
                                cx, sy, ppm, car, biome.isNight, MetricDims.ROAD_HALF_W * ppm,
                                sedanSprite = sedanSprite,
                                suvSprite = suvSprite,
                                truckSprite = truckSprite,
                                reflectionAlpha = reflectionAlpha,
                                timeSec = state.raceTimeSec,
                                tempPath = quadPath,
                                envTint = envTint,
                                fogAlpha = entityFog,
                                distM = item.distM,
                                playerX = if (sameBranch) state.playerX else 99f
                            )
                        }
                        DEPTH_RIVAL -> {
                            val rival = item.rival ?: continue
                            if (!sampleRoad(item.distM, roadPt, rival.branch)) continue
                            val rcX = roadPt[0]
                            val sy = roadPt[1]
                            val ppm = roadPt[2]
                            val cx = rcX + (rival.x * MetricDims.ROAD_HALF_W) * ppm
                            val entityFog = RashAtmosphericOptics.aerialScattering(
                                distM = item.distM,
                                startM = 62f,
                                density = fogDensityEntity,
                                maxFog = 0.70f
                            )
                            if (biome.wetAsphalt && ppm > 5f) {
                                val rBrush = if (rival.isCop) screenCache.wetReflCopBike else screenCache.wetReflRivalBike
                                val rH = 2.0f * ppm
                                withTransform({
                                    translate(left = 0f, top = sy)
                                    scale(scaleX = 1f, scaleY = rH, pivot = Offset.Zero)
                                }) {
                                    drawRect(
                                        brush = rBrush,
                                        topLeft = Offset(cx - 0.36f * ppm, 0f),
                                        size = Size(0.72f * ppm, 1f)
                                    )
                                }
                            }
                            drawRivalBikePro(
                                cx, sy, ppm, rival,
                                isTargetLocked = (rival.id == lockedLeftId || rival.id == lockedRightId),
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

            // Dynamic depth-layered Weather Atmosphere (Rain / Alpine Snow / Canyon Dust)
            drawWeatherParticles(
                w = w,
                h = h,
                weather = biome.weather,
                speed = state.playerSpeed,
                lean = state.playerLean,
                timeSec = state.raceTimeSec,
                inTunnel = state.inTunnel,
                qualityScale = qualityTier.particleScale
            )

            // Dynamic player bike LED headlight cone on night roads & inside dark mountain tunnels
            if (biome.isNight || state.inTunnel) {
                val beamTopY = horizonBaseY + h * 0.05f
                val beamBotY = h * 0.88f
                val beamSpanY = (beamBotY - beamTopY).coerceAtLeast(1f)
                val beamSpread = w * 0.24f
                val beamCenterX = w * 0.5f + state.playerLean * 34f
                quadPath.reset()
                quadPath.moveTo(beamCenterX - 18f, 1f)
                quadPath.lineTo(beamCenterX + 18f, 1f)
                quadPath.lineTo(beamCenterX + beamSpread, 0f)
                quadPath.lineTo(beamCenterX - beamSpread, 0f)
                quadPath.close()
                withTransform({
                    translate(left = 0f, top = beamTopY)
                    scale(scaleX = 1f, scaleY = beamSpanY, pivot = Offset.Zero)
                }) {
                    drawPath(
                        quadPath,
                        if (state.inTunnel) screenCache.headlightTunnelBrush else screenCache.headlightNightBrush
                    )
                }
            }

            // Tunnel dimming vignette when blasting through rock mountain portals
            if (state.inTunnel) {
                screenCache.tunnelVignette?.let { vig ->
                    drawRect(brush = vig, size = size)
                }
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
                            val drift = (state.raceTimeSec * 6.5f + p * 0.27f) % 1f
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

                // Wet-asphalt / cold-surface sheen drawn UNDER the player bike for correct layering.
                if (!state.inTunnel && !state.calmMode) {
                    val sh = shimmerHandle.shader
                    val br = shimmerHandle.brush
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && sh != null && br != null) {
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
                    } else {
                        // API 24-32 / no-runtime-shader fallback.
                        drawRect(
                            brush = shimmerHandle.fallbackBrush(w, h, horizonRatio, isColdOrWet),
                            topLeft = Offset(0f, h * horizonRatio),
                            size = Size(w, h * (1f - horizonRatio) + 2f),
                            alpha = if (biome.wetAsphalt) 0.55f else 0.30f
                        )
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

            // PASS 6 (POST-ENTITY): Lightweight ACES-inspired filmic split-tone grade,
            // peripheral nitro/redline optical halation & OLED anti-banding dither (API 33+ ULTRA)
            if (qualityTier.enableAgslPostFx && !state.calmMode) {
                val pSh = filmicPostHandle.shader
                val pBr = filmicPostHandle.brush
                if (pSh != null && pBr != null) {
                    pSh.setFloatUniform("uRes", w, h)
                    pSh.setFloatUniform("uTime", state.raceTimeSec)
                    pSh.setFloatUniform("uSpeedNorm", (state.playerSpeed / 190f).coerceIn(0f, 1f))
                    pSh.setFloatUniform("uNitro", if (state.isNitroActive) 1.0f else 0.0f)
                    pSh.setFloatUniform("uRedline", ((state.rpm - 0.82f) / 0.18f).coerceIn(0f, 1f))
                    pSh.setFloatUniform("uCalmMult", calmMult)
                    pSh.setFloatUniform("uWetness", if (biome.wetAsphalt) 1.0f else 0.0f)
                    pSh.setFloatUniform("uIsNight", if (biome.isNight) 1.0f else 0.0f)
                    pSh.setFloatUniform("uAccentTint", biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
                    drawRect(brush = pBr, size = size)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.inTunnel && !state.calmMode && !qualityTier.enableAgslRoadPbr && qualityTier.enableVolumetrics) {
                // HIGH-tier API 33 fallback only when road PBR explicitly disabled
                val sh = shimmerHandle.shader
                val br = shimmerHandle.brush
                if (sh != null && br != null) {
                    sh.setFloatUniform("uRes", w, h)
                    sh.setFloatUniform("uTime", state.raceTimeSec)
                    sh.setFloatUniform("uHorizonY", horizonRatio)
                    sh.setFloatUniform("uPlayerX", state.playerX)
                    sh.setFloatUniform("uPlayerZ", state.playerZ)
                    sh.setFloatUniform("uStrength", if (biome.wetAsphalt) 0.55f else 0.20f)
                    sh.setFloatUniform("uIsCold", if (isColdOrWet) 1.0f else 0.0f)
                    sh.setFloatUniform("uSunColor", biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
                    sh.setFloatUniform("uHorizonColor", horizonFog.red, horizonFog.green, horizonFog.blue)
                    sh.setFloatUniform("uSpeed", state.playerSpeed)
                    drawRect(brush = br, size = size)
                }
            }

            // Gentle cinematic photographic lens vignette unifying sky, skyline, road & foreground bike
            if (!state.calmMode) {
                screenCache.lensVignette?.let { vig ->
                    drawRect(brush = vig, size = size)
                }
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

            // Bullet Tracer Streaks & Muzzle Flash (periodic police / ambush gunfire!)
            val tracers = state.bulletTracers
            for (ti in 0 until tracers.size) {
                val tr = tracers[ti]
                val frac = (tr.life / tr.maxLife.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val x1 = tr.fromX * w
                val y1 = tr.fromY * h
                val x2 = tr.toX * w
                val y2 = tr.toY * h
                // Warm brass/incendiary ballistic tracer glow
                drawLine(
                    color = Color(0xFFFFA838).copy(alpha = (0.48f * frac * calmMult).coerceIn(0f, 1f)),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = (8.5f * frac + 1.8f),
                    cap = StrokeCap.Round
                )
                // White-hot tracer core
                drawLine(
                    color = Color(0xFFFFF4DC).copy(alpha = (0.94f * frac).coerceIn(0f, 1f)),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = (2.8f * frac + 0.9f),
                    cap = StrokeCap.Round
                )
                if (tr.isHit && frac > 0.3f) {
                    drawCircle(
                        color = Color(0xFFFFC14D).copy(alpha = 0.62f * frac),
                        radius = 20f * frac,
                        center = Offset(x2, y2)
                    )
                }
            }
            if (state.muzzleFlashAlpha > 0.04f) {
                val mfX = state.muzzleFlashX * w
                val mfY = state.muzzleFlashY * h
                val mfR = (38f + 26f * state.muzzleFlashAlpha) * (if (state.calmMode) 0.5f else 1f)
                drawCircle(
                    color = Color(0xFFFFB74D).copy(alpha = (0.48f * state.muzzleFlashAlpha * calmMult).coerceIn(0f, 0.5f)),
                    radius = mfR,
                    center = Offset(mfX, mfY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (0.78f * state.muzzleFlashAlpha * calmMult).coerceIn(0f, 0.78f)),
                    radius = mfR * 0.36f,
                    center = Offset(mfX, mfY)
                )
            }
            if (state.gunfireAlertTimer > 0.55f && !state.calmMode) {
                val alertA = ((state.gunfireAlertTimer - 0.55f) / 0.30f).coerceIn(0f, 1f)
                drawRect(
                    color = Color(0xFFFF1E42).copy(alpha = alertA * 0.14f),
                    size = size
                )
            }

            // Police siren red/blue edge pulse
            if (state.bustMeter > 0.05f) {
                val redPulse = sin(state.raceTimeSec * 14f) > 0f
                val sirenBrush = if (redPulse) screenCache.sirenRedBrush else screenCache.sirenBlueBrush
                drawRect(
                    brush = sirenBrush,
                    size = size,
                    alpha = (0.34f * state.bustMeter * calmMult).coerceIn(0f, 1f)
                )
            }

            // Directional Left / Right flanking threat chevrons (zero-alloc path & stroke reuse)
            val threatY = h * 0.64f
            if (state.threatLeft > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 16f)
                val alpha = (state.threatLeft * pulse).coerceIn(0f, 0.92f)
                val col = if (state.threatLeft > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                quadPath.reset()
                quadPath.moveTo(34f, threatY - 22f)
                quadPath.lineTo(14f, threatY)
                quadPath.lineTo(34f, threatY + 22f)
                drawPath(quadPath, color = col.copy(alpha = alpha), style = screenCache.threatStroke)
            }
            if (state.threatRight > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 16f)
                val alpha = (state.threatRight * pulse).coerceIn(0f, 0.92f)
                val col = if (state.threatRight > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                quadPath.reset()
                quadPath.moveTo(w - 34f, threatY - 22f)
                quadPath.lineTo(w - 14f, threatY)
                quadPath.lineTo(w - 34f, threatY + 22f)
                drawPath(quadPath, color = col.copy(alpha = alpha), style = screenCache.threatStroke)
            }

            // Low-HP crimson heartbeat edge vignette
            val hpFrac = state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)
            if (hpFrac < 0.35f) {
                val pulse = 0.45f + 0.55f * ((sin(state.raceTimeSec * 7.5f) + 1f) * 0.5f)
                val vigAlpha = (((0.35f - hpFrac) / 0.35f) * 0.36f * pulse * calmMult).coerceIn(0f, 1f)
                screenCache.lowHpVignette?.let { vig ->
                    drawRect(brush = vig, size = size, alpha = vigAlpha)
                }
            }

            // Monsoon lightning sky illumination (suppressed in Calm Mode)
            if (state.lightningFlash > 0.01f && !state.calmMode) {
                drawRect(
                    brush = screenCache.lightningBrush,
                    size = size,
                    alpha = (state.lightningFlash * 0.42f).coerceIn(0f, 1f)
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
                isRaining = biome.weather == RashWeather.RAIN,
                speed = state.playerSpeed,
                timeSec = state.raceTimeSec
            )

            // Progressive shattered helmet-visor cracks triggered by falls & low integrity!
            val hpLossFrac = (1f - hpFrac).coerceIn(0f, 1f)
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
