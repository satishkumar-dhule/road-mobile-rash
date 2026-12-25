package com.example.ui.rash.gl

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.rash.RashBiome
import com.example.rash.RashCameraView
import com.example.rash.RashCatalog
import com.example.rash.RashPropKind
import com.example.rash.RashUiState
import com.example.rash.RoadHazard
import com.example.rash.RoadHazardKind
import com.example.rash.TrafficKind
import com.example.ui.rash.MetricDims
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Super-optimized hardware-accelerated OpenGL ES 3D renderer for Apex Rash.
 * - Single mipmapped texture lookup per road pixel (15-30x faster fill-rate!)
 * - ONE single batched draw call for all terrain, ocean, guardrails, tunnels, trees,
 *   lamps, rocks, barricades, ramps, speed breakers, and gantries.
 * - ZERO per-frame FloatArray allocations (eliminates GC pauses & stutter!).
 * - Minimal shader state switches & cached uniform locations.
 */
internal class RashGlRenderer(context: Context) : GLSurfaceView.Renderer {

    @Volatile
    var stateSnapshot: RashUiState = RashUiState()

    private val textures = RashGlTextures(context)
    private val models3d = RashGlModels3D()

    // Shader programs
    private var roadProg = 0
    private var solidProg = 0
    private var cityProg = 0
    private var spriteProg = 0
    private var skyProg = 0

    // Road locs
    private var rMvp = 0; private var rPos = 0; private var rUv = 0; private var rDist = 0; private var rFlags = 0
    private var rTex = 0; private var rTint = 0; private var rSunColor = 0; private var rFogColor = 0
    private var rSkyHorizon = 0; private var rCamPos = 0; private var rSunDir = 0
    private var rFogScale = 0; private var rWet = 0; private var rNight = 0
    private var rFinishZ = 0; private var rPlayerX = 0; private var rLightning = 0
    private var rChopperX = 0; private var rChopperActive = 0

    // Solid locs
    private var sMvp = 0; private var sPos = 0; private var sColor = 0; private var sDist = 0
    private var sFogColor = 0; private var sSunColor = 0; private var sFogScale = 0

    // City textured facade locs
    private var cMvp = 0; private var cPos = 0; private var cUv = 0; private var cNormal = 0
    private var cTint = 0; private var cDist = 0; private var cTex = 0; private var cCamPos = 0
    private var cSunDir = 0; private var cSunColor = 0; private var cSkyHorizon = 0
    private var cFogColor = 0; private var cFogScale = 0; private var cNight = 0; private var cGlassReflect = 0

    // Sprite locs
    private var spMvp = 0; private var spPos = 0; private var spUv = 0; private var spDist = 0
    private var spTex = 0; private var spTint = 0; private var spAdd = 0
    private var spFogColor = 0; private var spFogScale = 0; private var spFogEnabled = 0

    // Sky locs
    private var kPos = 0; private var kUv = 0; private var kTex = 0; private var kFogColor = 0
    private var kSunColor = 0; private var kSunX = 0; private var kSunY = 0; private var kShowSun = 0
    private var kLightning = 0; private var kInTunnel = 0

    // Matrices & smoothed camera
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private var camZCur = 4.55f
    private var camHCur = 2.15f
    private var fovCur = 60f
    private var smoothRollDeg = 0f
    private var smoothSlope = 0f
    private var smoothLookAheadX = 0f
    private var screenW = 720
    private var screenH = 1280

    // Pre-allocated primitive arrays + direct FloatBuffers (ZERO GC churn per frame!)
    private val maxNodes = 36
    private val maxRoadFloats = (maxNodes + 2) * 6 * 7
    private val maxSolidFloats = 16000 * 8
    // 12 floats per vertex: x,y,z, u,v, nx,ny,nz, tr,tg,tb, dist (6 verts/quad = 72 floats/quad)
    private val maxCityFloats = 2600 * 12
    private val roadArr = FloatArray(maxRoadFloats)
    private val solidArr = FloatArray(maxSolidFloats)
    private val glassArr = FloatArray(maxCityFloats)
    private val decoArr = FloatArray(maxCityFloats)
    private val cyberArr = FloatArray(maxCityFloats)
    private val skyArr = FloatArray(6 * 4)
    private val quadArr = FloatArray(6 * 6)
    private var solidFloatCount = 0
    private var glassFloatCount = 0
    private var decoFloatCount = 0
    private var cyberFloatCount = 0

    private val roadBuf: FloatBuffer = allocBuf(maxRoadFloats)
    private val solidBuf: FloatBuffer = allocBuf(maxSolidFloats)
    private val glassBuf: FloatBuffer = allocBuf(maxCityFloats)
    private val decoBuf: FloatBuffer = allocBuf(maxCityFloats)
    private val cyberBuf: FloatBuffer = allocBuf(maxCityFloats)
    private val skyBuf: FloatBuffer = allocBuf(6 * 4)
    private val quadBuf: FloatBuffer = allocBuf(6 * 6)

    // Precomputed node spline
    private val nodeX = FloatArray(maxNodes + 1)
    private val nodeY = FloatArray(maxNodes + 1)
    private val nodeZ = FloatArray(maxNodes + 1)
    private val nodeSeg = IntArray(maxNodes + 1)

    // Active sprite state tracking to eliminate redundant GL calls
    private var spritePassBound = false
    private var boundTexId = -1
    private var blendAdditive = false

    private sealed class DrawEntry(val distM: Float) {
        class Car(dist: Float, val idx: Int) : DrawEntry(dist)
        class Rival(dist: Float, val idx: Int) : DrawEntry(dist)
        class Hazard(dist: Float, val haz: RoadHazard) : DrawEntry(dist)
        class Billboard(dist: Float, val x: Float, val y: Float, val segIdx: Int) : DrawEntry(dist)
    }
    private val drawQueue = ArrayList<DrawEntry>(96)
    private val distComparator = Comparator<DrawEntry> { a, b -> b.distM.compareTo(a.distM) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.06f, 0.09f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        roadProg = RashGlShaders.linkProgram(RashGlShaders.ROAD_VERT, RashGlShaders.ROAD_FRAG)
        solidProg = RashGlShaders.linkProgram(RashGlShaders.SOLID_VERT, RashGlShaders.SOLID_FRAG)
        cityProg = RashGlShaders.linkProgram(RashGlShaders.CITY_VERT, RashGlShaders.CITY_FRAG)
        spriteProg = RashGlShaders.linkProgram(RashGlShaders.SPRITE_VERT, RashGlShaders.SPRITE_FRAG)
        skyProg = RashGlShaders.linkProgram(RashGlShaders.SKY_VERT, RashGlShaders.SKY_FRAG)

        rMvp = GLES20.glGetUniformLocation(roadProg, "uMvp")
        rPos = GLES20.glGetAttribLocation(roadProg, "aPos")
        rUv = GLES20.glGetAttribLocation(roadProg, "aUv")
        rDist = GLES20.glGetAttribLocation(roadProg, "aDist")
        rFlags = GLES20.glGetAttribLocation(roadProg, "aFlags")
        rTex = GLES20.glGetUniformLocation(roadProg, "uRoadTex")
        rTint = GLES20.glGetUniformLocation(roadProg, "uRoadTint")
        rSunColor = GLES20.glGetUniformLocation(roadProg, "uSunColor")
        rFogColor = GLES20.glGetUniformLocation(roadProg, "uFogColor")
        rSkyHorizon = GLES20.glGetUniformLocation(roadProg, "uSkyHorizon")
        rCamPos = GLES20.glGetUniformLocation(roadProg, "uCamPos")
        rSunDir = GLES20.glGetUniformLocation(roadProg, "uSunDir")
        rFogScale = GLES20.glGetUniformLocation(roadProg, "uFogScale")
        rWet = GLES20.glGetUniformLocation(roadProg, "uWet")
        rNight = GLES20.glGetUniformLocation(roadProg, "uNight")
        rFinishZ = GLES20.glGetUniformLocation(roadProg, "uFinishZ")
        rPlayerX = GLES20.glGetUniformLocation(roadProg, "uPlayerX")
        rLightning = GLES20.glGetUniformLocation(roadProg, "uLightning")
        rChopperX = GLES20.glGetUniformLocation(roadProg, "uChopperX")
        rChopperActive = GLES20.glGetUniformLocation(roadProg, "uChopperActive")

        sMvp = GLES20.glGetUniformLocation(solidProg, "uMvp")
        sPos = GLES20.glGetAttribLocation(solidProg, "aPos")
        sColor = GLES20.glGetAttribLocation(solidProg, "aColor")
        sDist = GLES20.glGetAttribLocation(solidProg, "aDist")
        sFogColor = GLES20.glGetUniformLocation(solidProg, "uFogColor")
        sSunColor = GLES20.glGetUniformLocation(solidProg, "uSunColor")
        sFogScale = GLES20.glGetUniformLocation(solidProg, "uFogScale")

        cMvp = GLES20.glGetUniformLocation(cityProg, "uMvp")
        cPos = GLES20.glGetAttribLocation(cityProg, "aPos")
        cUv = GLES20.glGetAttribLocation(cityProg, "aUv")
        cNormal = GLES20.glGetAttribLocation(cityProg, "aNormal")
        cTint = GLES20.glGetAttribLocation(cityProg, "aTint")
        cDist = GLES20.glGetAttribLocation(cityProg, "aDist")
        cTex = GLES20.glGetUniformLocation(cityProg, "uTex")
        cCamPos = GLES20.glGetUniformLocation(cityProg, "uCamPos")
        cSunDir = GLES20.glGetUniformLocation(cityProg, "uSunDir")
        cSunColor = GLES20.glGetUniformLocation(cityProg, "uSunColor")
        cSkyHorizon = GLES20.glGetUniformLocation(cityProg, "uSkyHorizon")
        cFogColor = GLES20.glGetUniformLocation(cityProg, "uFogColor")
        cFogScale = GLES20.glGetUniformLocation(cityProg, "uFogScale")
        cNight = GLES20.glGetUniformLocation(cityProg, "uNight")
        cGlassReflect = GLES20.glGetUniformLocation(cityProg, "uGlassReflect")

        spMvp = GLES20.glGetUniformLocation(spriteProg, "uMvp")
        spPos = GLES20.glGetAttribLocation(spriteProg, "aPos")
        spUv = GLES20.glGetAttribLocation(spriteProg, "aUv")
        spDist = GLES20.glGetAttribLocation(spriteProg, "aDist")
        spTex = GLES20.glGetUniformLocation(spriteProg, "uTex")
        spTint = GLES20.glGetUniformLocation(spriteProg, "uTint")
        spAdd = GLES20.glGetUniformLocation(spriteProg, "uAddColor")
        spFogColor = GLES20.glGetUniformLocation(spriteProg, "uFogColor")
        spFogScale = GLES20.glGetUniformLocation(spriteProg, "uFogScale")
        spFogEnabled = GLES20.glGetUniformLocation(spriteProg, "uFogEnabled")

        kPos = GLES20.glGetAttribLocation(skyProg, "aPos")
        kUv = GLES20.glGetAttribLocation(skyProg, "aUv")
        kTex = GLES20.glGetUniformLocation(skyProg, "uTex")
        kFogColor = GLES20.glGetUniformLocation(skyProg, "uFogColor")
        kSunColor = GLES20.glGetUniformLocation(skyProg, "uSunColor")
        kSunX = GLES20.glGetUniformLocation(skyProg, "uSunX")
        kSunY = GLES20.glGetUniformLocation(skyProg, "uSunY")
        kShowSun = GLES20.glGetUniformLocation(skyProg, "uShowSun")
        kLightning = GLES20.glGetUniformLocation(skyProg, "uLightning")
        kInTunnel = GLES20.glGetUniformLocation(skyProg, "uInTunnel")

        textures.loadAll()
        models3d.initGl()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenW, screenH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val state = stateSnapshot
        if (state.segments.isEmpty()) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }

        val track = RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
        val biome = track.biome
        val segLen = RashCatalog.segmentLengthMeters
        val baseSegF = state.playerZ / segLen
        val baseSeg = baseSegF.toInt().coerceIn(0, state.segments.lastIndex)
        val segFrac = (baseSegF - baseSeg).coerceIn(0f, 1f)
        val nextSeg = (baseSeg + 1).coerceAtMost(state.segments.lastIndex)
        val curCurve = state.segments[baseSeg].curve + (state.segments[nextSeg].curve - state.segments[baseSeg].curve) * segFrac
        val baseElev = state.segments[baseSeg].elevation + (state.segments[nextSeg].elevation - state.segments[baseSeg].elevation) * segFrac

        val isCockpit = state.cameraView == RashCameraView.HELMET
        val preset = cameraPresetFor(state.cameraView)
        camZCur += (preset.camZ - camZCur) * 0.16f
        camHCur += (preset.camH - camHCur) * 0.16f
        fovCur += (preset.fov - fovCur) * 0.16f
        val calmMult = if (state.calmMode) 0.15f else 1.0f
        val crashDutch = if (state.crashTimer > 0f) sin(state.crashSpin * 0.6f) * 9.5f * calmMult else 0f
        val targetRoll = (state.playerLean * -preset.rollMult + curCurve * 0.14f + crashDutch).coerceIn(-12f, 12f)
        smoothRollDeg += (targetRoll - smoothRollDeg) * 0.16f
        smoothSlope += (state.roadSlope.coerceIn(-0.18f, 0.18f) - smoothSlope) * 0.14f

        val shakeMag = (state.shakeAmp * calmMult).coerceIn(0f, 0.30f)
        val shakeX = sin(state.raceTimeSec * 14f) * shakeMag * 0.08f
        val shakeY = cos(state.raceTimeSec * 16f) * shakeMag * 0.04f

        val slowMoFactor = (state.slowMoTimer / 0.58f).coerceIn(0f, 1f) * calmMult
        val draftFov = if (state.drafting) 3.0f else 0f
        val fovY = (fovCur + ((state.playerSpeed - 65f) / 190f).coerceIn(0f, 1f) * 7.5f + (if (state.isNitroActive) 5.5f else 0f) + draftFov - slowMoFactor * 7f).coerceIn(44f, 84f)
        Matrix.perspectiveM(projMatrix, 0, fovY, screenW.toFloat() / screenH.toFloat(), 0.4f, 440f)

        val playerXM = state.playerX * MetricDims.ROAD_HALF_W
        val eyeY = camHCur + state.playerY * (if (isCockpit) 0.85f else 0.52f) + state.suspOffset * 0.16f + shakeY
        val eyeX = playerXM + shakeX
        val eyeZ = -camZCur
        val lookDist = preset.lookDist
        val lookY = (eyeY - preset.lookDrop) + smoothSlope * lookDist * 0.25f
        val rollRad = Math.toRadians(smoothRollDeg.toDouble())
        val upX = sin(rollRad).toFloat()
        val upY = cos(rollRad).toFloat()

        val fogR = biome.fogTint.red
        val fogG = biome.fogTint.green
        val fogB = biome.fogTint.blue
        val skyR = biome.skyHorizon.red
        val skyG = biome.skyHorizon.green
        val skyB = biome.skyHorizon.blue
        val fogScale = if (state.inTunnel) 0.0085f else if (biome.isNight) 0.0044f else if (biome.wetAsphalt) 0.0038f else 0.0029f

        // Align PBR & road specular sun direction with the visible horizon sun
        val rawSunX = (state.skyOffset * 0.14f).coerceIn(-0.42f, 0.42f)
        val rawSunY = if (biome.isNight) 0.36f else 0.45f
        val rawSunZ = 0.85f
        val sunLen = kotlin.math.sqrt(rawSunX * rawSunX + rawSunY * rawSunY + rawSunZ * rawSunZ)
        val sunDirX = rawSunX / sunLen
        val sunDirY = rawSunY / sunLen
        val sunDirZ = rawSunZ / sunLen

        // Subtle apex look-ahead camera yaw on sweeping curves
        val targetLookX = (curCurve * 0.56f * calmMult).coerceIn(-1.9f, 1.9f)
        smoothLookAheadX += (targetLookX - smoothLookAheadX) * 0.10f

        GLES20.glClearColor(fogR * 0.45f, fogG * 0.45f, fogB * 0.45f, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Build 3D curved highway spline (+X = screen right)
        nodeX[0] = 0f; nodeY[0] = 0f; nodeZ[0] = 0f; nodeSeg[0] = baseSeg
        var curveDx = -(curCurve * segFrac) * 0.028f
        var curveWorldX = 0f
        for (n in 1..maxNodes) {
            val sIdx = (baseSeg + n).coerceAtMost(state.segments.lastIndex)
            val seg = state.segments[sIdx]
            curveDx += seg.curve * 0.028f
            curveWorldX += curveDx
            nodeX[n] = curveWorldX
            nodeY[n] = seg.elevation - baseElev
            nodeZ[n] = (n - segFrac) * segLen
            nodeSeg[n] = sIdx
        }

        // Flip X scale cleanly so world +X maps to screen RIGHT and sprites/text never mirror
        Matrix.setLookAtM(viewMatrix, 0, -eyeX, eyeY, eyeZ, -(playerXM + smoothLookAheadX), lookY, lookDist, -upX, upY, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.scaleM(vpMatrix, 0, -1f, 1f, 1f)

        // 2. Skybox panorama
        drawSkyPass(state, biome, fogR, fogG, fogB)

        // 3. Collect ALL solid 3D world geometry + props + gantries + hazards into ONE single batch!
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        solidFloatCount = 0
        glassFloatCount = 0
        decoFloatCount = 0
        cyberFloatCount = 0
        drawQueue.clear()

        val isUrbanTrack = state.selectedTrackIndex == 0 || state.selectedTrackIndex == 3
        val halfW = if (isUrbanTrack) MetricDims.ROAD_HALF_W * 1.02f else MetricDims.ROAD_HALF_W * 1.24f
        var rIdx = 0
        val finishSeg = (state.trackLength / segLen).toInt()

        // Immediate behind-camera road + terrain apron (z = -8..0) so steep hills, bridges, and camera roll never expose uncovered pixels!
        run {
            val s0 = state.segments[baseSeg]
            val f0 = if (s0.inTunnel) 1f else if (s0.onBridge) 2f else 0f
            val zApron = -10.0f
            val z0 = nodeZ[0]; val x0 = nodeX[0]; val y0 = nodeY[0]
            val absZA = state.playerZ + zApron
            val absZ0 = state.playerZ + z0
            rIdx = putRoad(rIdx, x0 - halfW, y0, z0, -1.24f, absZ0, z0, f0)
            rIdx = putRoad(rIdx, x0 + halfW, y0, z0, 1.24f, absZ0, z0, f0)
            rIdx = putRoad(rIdx, x0 + halfW, y0, zApron, 1.24f, absZA, 0f, f0)
            rIdx = putRoad(rIdx, x0 - halfW, y0, z0, -1.24f, absZ0, z0, f0)
            rIdx = putRoad(rIdx, x0 + halfW, y0, zApron, 1.24f, absZA, 0f, f0)
            rIdx = putRoad(rIdx, x0 - halfW, y0, zApron, -1.24f, absZA, 0f, f0)

            val isUrban0 = (state.selectedTrackIndex == 0 || state.selectedTrackIndex == 3) && !s0.onBridge && !s0.inTunnel
            if (isUrban0) {
                val sw = halfW + 4.4f
                val curbFace = 0.56f
                addSolidQuad(x0 - halfW, y0, z0, x0 - halfW, y0 + 0.16f, z0, x0 - halfW, y0 + 0.16f, zApron, x0 - halfW, y0, zApron, curbFace, curbFace, curbFace, 1f, 0f, 0f)
                addSolidQuad(x0 + halfW, y0 + 0.16f, z0, x0 + halfW, y0, z0, x0 + halfW, y0, zApron, x0 + halfW, y0 + 0.16f, zApron, curbFace, curbFace, curbFace, 1f, 0f, 0f)
                addSolidQuad(x0 - sw, y0 + 0.16f, z0, x0 - halfW, y0 + 0.16f, z0, x0 - halfW, y0 + 0.16f, zApron, x0 - sw, y0 + 0.16f, zApron, 0.50f, 0.51f, 0.53f, 1f, 0f, 0f)
                addSolidQuad(x0 + halfW, y0 + 0.16f, z0, x0 + sw, y0 + 0.16f, z0, x0 + sw, y0 + 0.16f, zApron, x0 + halfW, y0 + 0.16f, zApron, 0.50f, 0.51f, 0.53f, 1f, 0f, 0f)
                addSolidQuad(x0 - 120f, y0 + 0.14f, z0, x0 - sw, y0 + 0.14f, z0, x0 - sw, y0 + 0.14f, zApron, x0 - 120f, y0 + 0.14f, zApron, 0.14f, 0.15f, 0.18f, 1f, 0f, 0f)
                addSolidQuad(x0 + sw, y0 + 0.14f, z0, x0 + 120f, y0 + 0.14f, z0, x0 + 120f, y0 + 0.14f, zApron, x0 + sw, y0 + 0.14f, zApron, 0.14f, 0.15f, 0.18f, 1f, 0f, 0f)
            } else {
                val tc = if ((baseSeg / 2) % 2 == 0) biome.groundA else biome.groundB
                val terY = if (s0.onBridge) -5.5f else -0.06f
                addSolidQuad(x0 - 120f, y0 + terY, z0, x0 - halfW + 0.05f, y0 + terY, z0, x0 - halfW + 0.05f, y0 + terY, zApron, x0 - 120f, y0 + terY, zApron, tc.red, tc.green, tc.blue, 1f, 0f, 0f)
                addSolidQuad(x0 + halfW - 0.05f, y0 + terY, z0, x0 + 120f, y0 + terY, z0, x0 + 120f, y0 + terY, zApron, x0 + halfW - 0.05f, y0 + terY, zApron, tc.red, tc.green, tc.blue, 1f, 0f, 0f)
            }
        }

        for (i in maxNodes downTo 1) {
            val sFar = nodeSeg[i]
            val seg = state.segments[sFar]
            val xF = nodeX[i]; val yF = nodeY[i]; val zF = nodeZ[i]
            val xN = nodeX[i - 1]; val yN = nodeY[i - 1]; val zN = nodeZ[i - 1]
            val flag = if (seg.inTunnel) 1f else if (seg.onBridge) 2f else 0f
            val absZF = state.playerZ + zF
            val absZN = state.playerZ + zN

            // Road quad (direct primitive writes — zero allocation!)
            rIdx = putRoad(rIdx, xF - halfW, yF, zF, -1.24f, absZF, zF, flag)
            rIdx = putRoad(rIdx, xF + halfW, yF, zF, 1.24f, absZF, zF, flag)
            rIdx = putRoad(rIdx, xN + halfW, yN, zN, 1.24f, absZN, zN, flag)
            rIdx = putRoad(rIdx, xF - halfW, yF, zF, -1.24f, absZF, zF, flag)
            rIdx = putRoad(rIdx, xN + halfW, yN, zN, 1.24f, absZN, zN, flag)
            rIdx = putRoad(rIdx, xN - halfW, yN, zN, -1.24f, absZN, zN, flag)

            val bandEven = (sFar / 2) % 2 == 0
            val isUrban = (state.selectedTrackIndex == 0 || state.selectedTrackIndex == 3) && !seg.onBridge && !seg.inTunnel
            if (isUrban) {
                val sw = halfW + 4.4f
                val curbFace = if (bandEven) 0.58f else 0.50f
                val slabTone = if (bandEven) 0.44f else 0.39f
                // Vertical concrete curb face
                addSolidQuad(xF - halfW, yF, zF, xF - halfW, yF + 0.18f, zF, xN - halfW, yN + 0.18f, zN, xN - halfW, yN, zN, curbFace, curbFace, curbFace + 0.02f, 1f, zF, zN)
                addSolidQuad(xF + halfW, yF + 0.18f, zF, xF + halfW, yF, zF, xN + halfW, yN, zN, xN + halfW, yN + 0.18f, zN, curbFace, curbFace, curbFace + 0.02f, 1f, zF, zN)
                // Concrete pedestrian sidewalk walkway
                addSolidQuad(xF - sw, yF + 0.18f, zF, xF - halfW, yF + 0.18f, zF, xN - halfW, yN + 0.18f, zN, xN - sw, yN + 0.18f, zN, slabTone, slabTone + 0.01f, slabTone + 0.03f, 1f, zF, zN)
                addSolidQuad(xF + halfW, yF + 0.18f, zF, xF + sw, yF + 0.18f, zF, xN + sw, yN + 0.18f, zN, xN + halfW, yN + 0.18f, zN, slabTone, slabTone + 0.01f, slabTone + 0.03f, 1f, zF, zN)
                // Foundation under city blocks
                addSolidQuad(xF - 120f, yF + 0.14f, zF, xF - sw, yF + 0.14f, zF, xN - sw, yN + 0.14f, zN, xN - 120f, yN + 0.14f, zN, 0.11f, 0.12f, 0.15f, 1f, zF, zN)
                addSolidQuad(xF + sw, yF + 0.14f, zF, xF + 120f, yF + 0.14f, zF, xN + 120f, yN + 0.14f, zN, xN + sw, yN + 0.14f, zN, 0.11f, 0.12f, 0.15f, 1f, zF, zN)
            } else {
                // Terrain skirts
                val gr: Float; val gg: Float; val gb: Float
                if (seg.onBridge && biome.hasOceanLeft) {
                    gr = if (bandEven) 0.08f else 0.06f; gg = if (bandEven) 0.29f else 0.24f; gb = if (bandEven) 0.37f else 0.31f
                } else if (seg.onBridge) {
                    gr = if (bandEven) 0.06f else 0.04f; gg = if (bandEven) 0.09f else 0.07f; gb = if (bandEven) 0.14f else 0.11f
                } else {
                    val gc = if (bandEven) biome.groundA else biome.groundB
                    gr = gc.red; gg = gc.green; gb = gc.blue
                }
                val terYOff = if (seg.onBridge) -5.5f else -0.06f
                val lR = if (biome.hasOceanLeft && !seg.onBridge) 0.08f else gr
                val lG = if (biome.hasOceanLeft && !seg.onBridge) 0.30f else gg
                val lB = if (biome.hasOceanLeft && !seg.onBridge) 0.38f else gb

                addSolidQuad(xF - 120f, yF + terYOff, zF, xF - halfW + 0.05f, yF + terYOff, zF, xN - halfW + 0.05f, yN + terYOff, zN, xN - 120f, yN + terYOff, zN, lR, lG, lB, 1f, zF, zN)
                addSolidQuad(xF + halfW - 0.05f, yF + terYOff, zF, xF + 120f, yF + terYOff, zF, xN + 120f, yN + terYOff, zN, xN + halfW - 0.05f, yN + terYOff, zN, gr, gg, gb, 1f, zF, zN)

                // Guardrails (batched!)
                val railOff = MetricDims.RAIL_OFFSET_X
                val railH = if (seg.onBridge) 1.38f else MetricDims.RAIL_HEIGHT
                val rs = if (seg.onBridge) 0.78f else if (bandEven) 0.68f else 0.56f
                addSolidQuad(xF - railOff, yF + railH * 0.45f, zF, xF - railOff, yF + railH, zF, xN - railOff, yN + railH, zN, xN - railOff, yN + railH * 0.45f, zN, rs, rs + 0.03f, rs + 0.06f, 1f, zF, zN)
                addSolidQuad(xF + railOff, yF + railH * 0.45f, zF, xF + railOff, yF + railH, zF, xN + railOff, yN + railH, zN, xN + railOff, yN + railH * 0.45f, zN, rs, rs + 0.03f, rs + 0.06f, 1f, zF, zN)
            }

            // Tunnels (batched!)
            if (seg.inTunnel) {
                val tw = 9.4f; val th = 7.6f
                val sh = if (bandEven) 0.14f else 0.11f
                addSolidQuad(xF - tw, yF, zF, xF - tw, yF + th, zF, xN - tw, yN + th, zN, xN - tw, yN, zN, sh + 0.02f, sh, sh - 0.01f, 1f, zF, zN)
                addSolidQuad(xF + tw, yF, zF, xF + tw, yF + th, zF, xN + tw, yN + th, zN, xN + tw, yN, zN, sh + 0.02f, sh, sh - 0.01f, 1f, zF, zN)
                addSolidQuad(xF - tw, yF + th, zF, xF + tw, yF + th, zF, xN + tw, yN + th, zN, xN - tw, yN + th, zN, sh * 0.6f, sh * 0.58f, sh * 0.55f, 1f, zF, zN)
                if (sFar % 2 == 0) {
                    addSolidQuad(xF - 4.0f, yF + th - 0.2f, zF, xF - 3.0f, yF + th - 0.2f, zF, xF - 3.0f, yF + th - 0.2f, zF + 1.4f, xF - 4.0f, yF + th - 0.2f, zF + 1.4f, 1f, 0.78f, 0.38f, 1f, zF, zF)
                    addSolidQuad(xF + 3.0f, yF + th - 0.2f, zF, xF + 4.0f, yF + th - 0.2f, zF, xF + 4.0f, yF + th - 0.2f, zF + 1.4f, xF + 3.0f, yF + th - 0.2f, zF + 1.4f, 1f, 0.78f, 0.38f, 1f, zF, zF)
                }
            }

            // Finish & Gantry beams (batched!)
            if (sFar == finishSeg || seg.rightProp == RashPropKind.GANTRY) {
                val isChk = sFar == finishSeg
                val by = yF + 6.8f
                addSolidQuad(xF - 9.2f, yF, zF, xF - 8.6f, yF, zF, xF - 8.6f, by, zF, xF - 9.2f, by, zF, 0.24f, 0.27f, 0.32f, 1f, zF, zF)
                addSolidQuad(xF + 8.6f, yF, zF, xF + 9.2f, yF, zF, xF + 9.2f, by, zF, xF + 8.6f, by, zF, 0.24f, 0.27f, 0.32f, 1f, zF, zF)
                val br = if (isChk) 0.96f else track.accent.red
                val bg = if (isChk) 0.78f else track.accent.green
                val bb = if (isChk) 0.14f else track.accent.blue
                addSolidQuad(xF - 9.2f, by - 1.1f, zF, xF + 9.2f, by - 1.1f, zF, xF + 9.2f, by + 0.35f, zF, xF - 9.2f, by + 0.35f, zF, br, bg, bb, 1f, zF, zF)
            }

            // Roadside props (batched into solidBuf! Billboards queued for poster texture pass)
            if (seg.leftProp != RashPropKind.NONE) addBatchedProp(xF, yF, zF, -1, seg.leftProp, seg.propScale, sFar)
            if (seg.rightProp != RashPropKind.NONE && seg.rightProp != RashPropKind.GANTRY) addBatchedProp(xF, yF, zF, 1, seg.rightProp, seg.propScale, sFar)

            // Layered 3D textured skyline backdrop towers (urban) or mountain ridges (rural/coastal)
            if (isUrban && sFar % 3 == 0 && !seg.inTunnel) {
                val isCyberTrack = state.selectedTrackIndex == 3
                val batchId = if (isCyberTrack && sFar % 2 == 0) 2 else if (sFar % 2 == 0) 0 else 1
                val hL = 42f + (sFar % 5) * 9.5f
                val hR = 46f + ((sFar + 2) % 5) * 9.0f
                val wT = 14f + (sFar % 3) * 4.5f
                val dT = 18f
                val rBackX = xF + 30f + (sFar % 3) * 5.5f
                val lBackX = xF - 30f - ((sFar + 1) % 3) * 5.5f
                addTexturedCityBox(
                    batch = batchId, cx = rBackX, y = yF, cz = zF,
                    w = wT, h = hR, d = dT, side = 1,
                    tintR = 0.84f, tintG = 0.88f, tintB = 0.94f, dist = zF
                )
                addTexturedCityBox(
                    batch = batchId, cx = lBackX, y = yF, cz = zF,
                    w = wT, h = hL, d = dT, side = -1,
                    tintR = 0.82f, tintG = 0.86f, tintB = 0.92f, dist = zF
                )
            } else if (!isUrban && sFar % 5 == 0 && !seg.inTunnel) {
                val mNear = biome.mountainNear
                val mFar = biome.mountainFar
                val hNear = 13f + (sFar % 4) * 5.2f
                val hFar = 23f + (sFar % 3) * 6.8f
                val zSpan = segLen * 2.8f
                    // Right flank ridges
                    val rNearX = xF + 42f + (sFar % 3) * 10f
                    addSolidQuad(
                        rNearX, yF - 0.5f, zF + zSpan,
                        rNearX, yF - 0.5f, zF - zSpan,
                        rNearX + 12f, yF + hNear, zF - zSpan * 0.35f,
                        rNearX + 10f, yF + hNear * 0.86f, zF + zSpan * 0.38f,
                        mNear.red, mNear.green, mNear.blue, 1f, zF + zSpan, zF - zSpan
                    )
                    val rFarX = xF + 88f + (sFar % 2) * 14f
                    addSolidQuad(
                        rFarX, yF - 1.0f, zF + zSpan * 1.4f,
                        rFarX, yF - 1.0f, zF - zSpan * 1.4f,
                        rFarX + 18f, yF + hFar, zF - zSpan * 0.4f,
                        rFarX + 16f, yF + hFar * 0.88f, zF + zSpan * 0.4f,
                        mFar.red, mFar.green, mFar.blue, 1f, zF + zSpan, zF - zSpan
                    )
                    // Left flank ridges (omit near ridges on ocean coast so sea stays open!)
                    if (!biome.hasOceanLeft) {
                        val lNearX = xF - 44f - (sFar % 3) * 10f
                        addSolidQuad(
                            lNearX, yF - 0.5f, zF - zSpan,
                            lNearX, yF - 0.5f, zF + zSpan,
                            lNearX - 10f, yF + hNear * 0.88f, zF + zSpan * 0.36f,
                            lNearX - 12f, yF + hNear, zF - zSpan * 0.36f,
                            mNear.red, mNear.green, mNear.blue, 1f, zF - zSpan, zF + zSpan
                        )
                    }
            }
        }

        // Batch solid parts of upright road hazards (speed breakers, barricades, roadwork, stunt ramps, signal gantries)
        for (hz in state.hazards) {
            val dz = hz.z - state.playerZ
            if (dz !in 0.8f..165f) continue
            val rx = sampleRoadX(dz, segLen, segFrac)
            val ry = sampleRoadY(dz, segLen, segFrac)
            val cx = rx + hz.x * MetricDims.ROAD_HALF_W
            when (hz.kind) {
                RoadHazardKind.SPEED_BREAKER -> {
                    addSolidQuad(rx - 7.1f, ry + 0.04f, dz - 0.6f, rx + 7.1f, ry + 0.04f, dz - 0.6f, rx + 7.1f, ry + 0.24f, dz, rx - 7.1f, ry + 0.24f, dz, 1f, 0.76f, 0.05f, 1f, dz, dz)
                }
                RoadHazardKind.TRAFFIC_SIGNAL -> {
                    val beamY = ry + 6.6f
                    addSolidQuad(rx - 9.0f, ry, dz, rx - 8.55f, ry, dz, rx - 8.55f, beamY, dz, rx - 9.0f, beamY, dz, 0.2f, 0.23f, 0.28f, 1f, dz, dz)
                    addSolidQuad(rx + 8.55f, ry, dz, rx + 9.0f, ry, dz, rx + 9.0f, beamY, dz, rx + 8.55f, beamY, dz, 0.2f, 0.23f, 0.28f, 1f, dz, dz)
                    addSolidQuad(rx - 9.0f, beamY - 0.3f, dz, rx + 9.0f, beamY - 0.3f, dz, rx + 9.0f, beamY + 0.2f, dz, rx - 9.0f, beamY + 0.2f, dz, 0.26f, 0.3f, 0.36f, 1f, dz, dz)
                }
                else -> Unit
            }
            if (hz.kind == RoadHazardKind.CATTLE || hz.kind == RoadHazardKind.PEDESTRIAN ||
                hz.kind == RoadHazardKind.DOG_PACK || hz.kind == RoadHazardKind.LANDSLIDE ||
                hz.kind == RoadHazardKind.BARRICADE || hz.kind == RoadHazardKind.ROADWORK_ZONE ||
                hz.kind == RoadHazardKind.STUNT_RAMP || hz.kind == RoadHazardKind.TRAFFIC_SIGNAL ||
                hz.kind == RoadHazardKind.POTHOLE || hz.kind == RoadHazardKind.OIL_SLICK ||
                hz.kind == RoadHazardKind.WATER_PUDDLE
            ) {
                drawQueue.add(DrawEntry.Hazard(dz, hz))
            }
        }

        // SINGLE DRAW CALL for ALL solid world geometry!
        flushSolidBatch(fogR, fogG, fogB, biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue, fogScale)

        // UP TO 3 SINGLE-BATCH DRAW CALLS for the entire photorealistic textured 3D metropolis!
        val isNightFloat = if (biome.isNight) 1f else 0f
        flushCityBatch(
            arr = glassArr, buf = glassBuf, floatCount = glassFloatCount,
            texId = textures.facadeGlassTex, glassReflect = 0.88f,
            camX = eyeX, camY = eyeY, camZ = eyeZ,
            sunDirX = sunDirX, sunDirY = sunDirY, sunDirZ = sunDirZ,
            sunR = biome.sunColor.red, sunG = biome.sunColor.green, sunB = biome.sunColor.blue,
            skyR = skyR, skyG = skyG, skyB = skyB,
            fogR = fogR, fogG = fogG, fogB = fogB, fogScale = fogScale, isNight = isNightFloat
        )
        flushCityBatch(
            arr = decoArr, buf = decoBuf, floatCount = decoFloatCount,
            texId = textures.facadeArtDecoTex, glassReflect = 0.32f,
            camX = eyeX, camY = eyeY, camZ = eyeZ,
            sunDirX = sunDirX, sunDirY = sunDirY, sunDirZ = sunDirZ,
            sunR = biome.sunColor.red, sunG = biome.sunColor.green, sunB = biome.sunColor.blue,
            skyR = skyR, skyG = skyG, skyB = skyB,
            fogR = fogR, fogG = fogG, fogB = fogB, fogScale = fogScale, isNight = isNightFloat
        )
        flushCityBatch(
            arr = cyberArr, buf = cyberBuf, floatCount = cyberFloatCount,
            texId = textures.facadeCyberTex, glassReflect = 0.72f,
            camX = eyeX, camY = eyeY, camZ = eyeZ,
            sunDirX = sunDirX, sunDirY = sunDirY, sunDirZ = sunDirZ,
            sunR = biome.sunColor.red, sunG = biome.sunColor.green, sunB = biome.sunColor.blue,
            skyR = skyR, skyG = skyG, skyB = skyB,
            fogR = fogR, fogG = fogG, fogB = fogB, fogScale = fogScale, isNight = 1f
        )

        // SINGLE DRAW CALL for mipmapped PBR highway deck!
        drawRoadBatch(
            rIdx, state, biome, fogR, fogG, fogB,
            skyR, skyG, skyB,
            eyeX, eyeY, eyeZ,
            sunDirX, sunDirY, sunDirZ,
            fogScale
        )

        // 4. Queue vehicles & rivals with near/far culling (beyond 165m fog obscures distant traffic)
        val minVisZ = eyeZ + RashGlSafety.MIN_SPRITE_CAM_DIST_M
        for (i in state.traffic.indices) {
            val dz = state.traffic[i].z - state.playerZ
            if (dz in minVisZ..165f) drawQueue.add(DrawEntry.Car(dz, i))
        }
        for (i in state.rivals.indices) {
            val dz = state.rivals[i].z - state.playerZ
            if (dz in minVisZ..165f) drawQueue.add(DrawEntry.Rival(dz, i))
        }
        drawQueue.sortWith(distComparator)

        // Begin sprite shader pass ONCE
        beginSpritePass(fogR, fogG, fogB, fogScale)

        // Pass A: Ground decals (shadows, puddles, oil slicks, potholes, clamped headlight cones)
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        for (item in drawQueue) {
            when (item) {
                is DrawEntry.Hazard -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (item.distM - eyeZ < 2.8f || camAlpha <= 0.01f) continue
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac) + 0.08f
                    val cx = rx + item.haz.x * MetricDims.ROAD_HALF_W
                    when (item.haz.kind) {
                        RoadHazardKind.POTHOLE -> drawGroundDecal(textures.shadowTex, cx, ry, item.distM, 1.9f, 1.3f, 0.06f, 0.06f, 0.08f, 0.92f * camAlpha)
                        RoadHazardKind.OIL_SLICK -> drawGroundDecal(textures.shadowTex, cx, ry, item.distM, 2.8f, 2.2f, 0.24f, 0.14f, 0.36f, 0.84f * camAlpha)
                        RoadHazardKind.WATER_PUDDLE -> {
                            val wa = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.44f)
                            if (wa > 0.01f) drawGroundDecal(textures.glowTex, cx, ry, item.distM, 4.8f, 3.0f, 0.35f, 0.66f, 0.88f, wa)
                        }
                        else -> Unit
                    }
                }
                is DrawEntry.Car -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val car = state.traffic[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + car.x * MetricDims.ROAD_HALF_W
                    drawGroundDecal(textures.shadowTex, cx, ry + 0.06f, item.distM, if (car.kind == TrafficKind.PICKUP) 2.9f else 2.4f, 4.2f, 0f, 0f, 0f, 0.80f * camAlpha)
                    val beamAlpha = RashGlSafety.headlightDecalAlpha(item.distM, eyeZ, if (biome.isNight) 0.34f else 0.14f)
                    if (car.oncoming && beamAlpha > 0.01f) {
                        drawGroundDecal(textures.glowTex, cx, ry + 0.07f, item.distM - 3.2f, 2.6f, 5.6f, 1f, 0.94f, 0.72f, beamAlpha, additive = true)
                    } else if (biome.wetAsphalt && beamAlpha > 0.01f) {
                        drawGroundDecal(textures.glowTex, cx, ry + 0.07f, item.distM - 2.0f, 2.1f, 3.8f, 1f, 0.18f, 0.18f, beamAlpha * 0.75f, additive = true)
                    }
                }
                is DrawEntry.Rival -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val riv = state.rivals[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    drawGroundDecal(textures.shadowTex, rx + riv.x * MetricDims.ROAD_HALF_W, ry + 0.06f, item.distM, 1.4f, 2.8f, 0f, 0f, 0f, 0.76f * camAlpha)
                }
                else -> Unit
            }
        }
        // Player ground contact shadow (in Pass A while depthMask is false!)
        if (!isCockpit) {
            val pxShadow = state.playerX * MetricDims.ROAD_HALF_W
            val shadowScale = (1f - state.playerY * 0.24f).coerceIn(0.45f, 1f)
            if (state.crashTimer > 0f) {
                val elapsed = (0.95f - state.crashTimer).coerceIn(0f, 0.95f)
                val side = if (state.playerLean >= 0f) 1f else -1f
                drawGroundDecal(textures.shadowTex, pxShadow - side * (elapsed * 0.55f).coerceAtMost(0.75f), 0.03f, 0f, 1.55f, 2.2f, 0f, 0f, 0f, 0.80f)
                val riderX = pxShadow + side * (0.42f + elapsed * 1.15f).coerceAtMost(1.55f)
                val bounceY = sin((elapsed / 0.72f).coerceIn(0f, 1f) * Math.PI).toFloat() * 1.18f
                val rShadow = (1f - bounceY * 0.28f).coerceIn(0.45f, 1f)
                drawGroundDecal(textures.shadowTex, riderX, 0.03f, 0.28f, 1.15f * rShadow, 1.55f * rShadow, 0f, 0f, 0f, 0.76f * rShadow)
            } else {
                drawGroundDecal(textures.shadowTex, pxShadow, 0.03f, 0f, 1.25f * shadowScale, 2.2f * shadowScale, 0f, 0f, 0f, 0.85f * shadowScale)
            }
        }
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        endSpritePass()

        // Pass B: True 3D Lit PUBG/BGMI Operators, Superbikes, Traffic Cars & Hazards!
        GLES20.glDepthMask(true)
        models3d.beginPass(
            camX = eyeX, camY = eyeY, camZ = eyeZ,
            sunR = biome.sunColor.red, sunG = biome.sunColor.green, sunB = biome.sunColor.blue,
            fogR = fogR, fogG = fogG, fogB = fogB, fogScale = fogScale,
            skyR = skyR, skyG = skyG, skyB = skyB,
            sunDirX = sunDirX, sunDirY = sunDirY, sunDirZ = sunDirZ,
            textures = textures
        )
        val wheelSpinDeg = -(state.playerZ / (2f * Math.PI.toFloat() * 0.31f)) * 360f
        for (item in drawQueue) {
            when (item) {
                is DrawEntry.Car -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val car = state.traffic[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + car.x * MetricDims.ROAD_HALF_W
                    val isTruck = car.kind == TrafficKind.PICKUP && (car.id % 2 == 1)
                    val isSuv = car.kind == TrafficKind.PICKUP && !isTruck
                    val shade = if (biome.isNight) 0.76f else 1f
                    val carSpin = wheelSpinDeg * (if (car.oncoming) -0.8f else 0.7f)
                    val isTaxi = car.kind == TrafficKind.TAXI
                    val isPolice = car.kind == TrafficKind.POLICE
                    models3d.drawTrafficCar(
                        vpMatrix, cx, ry, item.distM,
                        oncoming = car.oncoming, isSuv = isSuv, isTruck = isTruck,
                        wheelSpinDeg = carSpin,
                        r = car.color.red * shade, g = car.color.green * shade, b = car.color.blue * shade,
                        alpha = camAlpha,
                        detailLod = item.distM < 48f,
                        isTaxi = isTaxi,
                        isPolice = isPolice
                    )
                }
                is DrawEntry.Rival -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val r = state.rivals[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + r.x * MetricDims.ROAD_HALF_W
                    val bR = if (r.isCop) 0.14f else r.bikeColor.red
                    val bG = if (r.isCop) 0.22f else r.bikeColor.green
                    val bB = if (r.isCop) 0.38f else r.bikeColor.blue
                    val sR = if (r.isCop) 0.12f else r.jacketColor.red
                    val sG = if (r.isCop) 0.18f else r.jacketColor.green
                    val sB = if (r.isCop) 0.32f else r.jacketColor.blue
                    if (r.wrecked) {
                        val elapsed = (3.2f - r.wreckTimer).coerceIn(0f, 3.2f)
                        val side = if (r.vx >= 0f) 1f else -1f
                        models3d.drawWreckedOperatorAndBike(
                            vpMatrix, cx, ry, item.distM,
                            elapsed = elapsed, side = side,
                            operatorIndex = r.operatorIndex, isCop = r.isCop,
                            bikeR = bR, bikeG = bG, bikeB = bB,
                            suitR = sR, suitG = sG, suitB = sB, alpha = camAlpha
                        )
                    } else {
                        val hit = r.hitFlash.coerceIn(0f, 1f) * 0.22f
                        models3d.drawMountedOperatorAndBike(
                            vpMatrix = vpMatrix, x = cx, y = ry, z = item.distM,
                            leanDeg = r.lean * 28f, wheelSpinDeg = wheelSpinDeg,
                            operatorIndex = r.operatorIndex, isCop = r.isCop,
                            bikeR = bR, bikeG = bG, bikeB = bB,
                            suitR = sR, suitG = sG, suitB = sB,
                            attackAnim = r.swingAnim, attackSide = if (r.swingSide >= 0) 1 else -1,
                            attackIsKick = (r.id % 2 == 0), alpha = camAlpha, hitAdd = hit,
                            detailLod = item.distM < 44f
                        )
                    }
                }
                is DrawEntry.Hazard -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val hz = item.haz
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + hz.x * MetricDims.ROAD_HALF_W
                    when (hz.kind) {
                        RoadHazardKind.CATTLE -> models3d.drawHazard3D(vpMatrix, models3d.cattleMesh, cx, ry, item.distM, yawDeg = if (hz.vx < 0f) 180f else 0f, alpha = camAlpha)
                        RoadHazardKind.PEDESTRIAN -> models3d.drawHazard3D(vpMatrix, models3d.pedestrianMesh, cx, ry, item.distM, yawDeg = if (hz.vx < 0f) -90f else 90f, alpha = camAlpha)
                        RoadHazardKind.DOG_PACK -> {
                            val dir = if (hz.vx < 0f) -1f else 1f
                            models3d.drawHazard3D(vpMatrix, models3d.dogMesh, cx, ry, item.distM, yawDeg = dir * 90f, alpha = camAlpha)
                            models3d.drawHazard3D(vpMatrix, models3d.dogMesh, cx - dir * 0.9f, ry, item.distM + 0.55f, yawDeg = dir * 90f, alpha = camAlpha)
                        }
                        RoadHazardKind.LANDSLIDE -> models3d.drawHazard3D(vpMatrix, models3d.landslideMesh, cx, ry, item.distM, alpha = camAlpha)
                        RoadHazardKind.BARRICADE -> models3d.drawHazard3D(vpMatrix, models3d.barricadeMesh, cx, ry, item.distM, alpha = camAlpha)
                        RoadHazardKind.ROADWORK_ZONE -> models3d.drawHazard3D(vpMatrix, models3d.roadworkMesh, cx, ry, item.distM, alpha = camAlpha)
                        RoadHazardKind.STUNT_RAMP -> models3d.drawHazard3D(vpMatrix, models3d.rampMesh, cx, ry, item.distM, alpha = camAlpha)
                        else -> Unit
                    }
                }
                else -> Unit
            }
        }

        // Player 3D PUBG/BGMI Operator + Superbike
        val playerBikeSpec = RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
        val playerOpSpec = RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first()
        if (!isCockpit) {
            val lungeX = if (state.attackAnim > 0.02f) state.attackSide * sin(state.attackAnim * Math.PI).toFloat() * 0.22f else 0f
            val px = state.playerX * MetricDims.ROAD_HALF_W + lungeX
            val airLift = state.playerY * 0.9f
            if (state.crashTimer > 0f) {
                val elapsed = (0.95f - state.crashTimer).coerceIn(0f, 0.95f)
                val side = if (state.playerLean >= 0f) 1f else -1f
                models3d.drawWreckedOperatorAndBike(
                    vpMatrix, px, 0.02f, 0f,
                    elapsed = elapsed, side = side,
                    operatorIndex = playerOpSpec.id, isCop = false,
                    bikeR = playerBikeSpec.primaryColor.red, bikeG = playerBikeSpec.primaryColor.green, bikeB = playerBikeSpec.primaryColor.blue,
                    suitR = playerOpSpec.suitColor.red, suitG = playerOpSpec.suitColor.green, suitB = playerOpSpec.suitColor.blue,
                    alpha = 1f
                )
            } else {
                val strikeLean = if (state.attackAnim > 0.02f) state.attackSide * sin(state.attackAnim * Math.PI).toFloat() * 14f else 0f
                val deg = state.playerLean * 26f + strikeLean
                val invulnAlpha = if (state.invulnTimer > 0f) (0.68f + 0.24f * sin(state.raceTimeSec * 9f)) else 1f
                models3d.drawMountedOperatorAndBike(
                    vpMatrix = vpMatrix,
                    x = px, y = airLift, z = 0f,
                    leanDeg = deg, pitchDeg = -state.pitch * 9f,
                    wheelSpinDeg = wheelSpinDeg,
                    operatorIndex = playerOpSpec.id, isCop = false,
                    bikeR = playerBikeSpec.primaryColor.red, bikeG = playerBikeSpec.primaryColor.green, bikeB = playerBikeSpec.primaryColor.blue,
                    suitR = playerOpSpec.suitColor.red, suitG = playerOpSpec.suitColor.green, suitB = playerOpSpec.suitColor.blue,
                    attackAnim = state.attackAnim, attackSide = if (state.attackSide >= 0) 1 else -1,
                    attackIsKick = state.attackIsKick, weapon = state.equippedWeapon,
                    alpha = invulnAlpha
                )
            }
        }
        models3d.endPass()

        // Pass C: Billboards, HP Bars & Distance-Clamped Glow Flares
        beginSpritePass(fogR, fogG, fogB, fogScale)
        GLES20.glDepthMask(true)
        val lockedL = state.closestLeftRival?.id
        val lockedR = state.closestRightRival?.id
        for (item in drawQueue) {
            when (item) {
                is DrawEntry.Billboard -> {
                    if (item.distM - eyeZ < 2.2f) continue
                    val tex = if (item.segIdx % 2 == 0) textures.posterRallyTex else textures.posterHighwayTex
                    drawBillboard(tex, item.x, item.y + 4.1f, item.distM, 7.2f, 3.6f, 1f, 1f, 1f, 1f, 0f, 0f, 0f, fogEnabled = 1f)
                }
                is DrawEntry.Car -> {
                    val car = state.traffic[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + car.x * MetricDims.ROAD_HALF_W
                    val isTruck = car.kind == TrafficKind.PICKUP && (car.id % 2 == 1)
                    val isSuv = car.kind == TrafficKind.PICKUP && !isTruck
                    val realW = if (isTruck) 2.28f else if (isSuv) 2.04f else 1.84f
                    val zF = item.distM + (if (car.oncoming) -2.2f else -2.2f)
                    if (car.kind == TrafficKind.POLICE) {
                        val sinP = sin(state.raceTimeSec * 9.5f + car.id)
                        val wR = RashGlSafety.smoothBeaconWeight(sinP)
                        val wB = RashGlSafety.smoothBeaconWeight(-sinP)
                        val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, if (biome.isNight) 0.78f else 0.56f)
                        if (ga > 0.01f) {
                            val ly = ry + (if (isSuv) 1.82f else 1.56f)
                            drawGlow(cx - 0.34f, ly, item.distM - 0.18f, 0.85f, 1f, 0.16f, 0.22f, ga * wR)
                            drawGlow(cx + 0.34f, ly, item.distM - 0.18f, 0.85f, 0.14f, 0.42f, 1f, ga * wB)
                        }
                    }
                    if (car.oncoming) {
                        val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, if (biome.isNight) 0.72f else 0.38f)
                        if (ga > 0.01f) {
                            val ly = ry + (if (isTruck) 0.80f else 0.72f)
                            drawGlow(cx - realW * 0.34f, ly, zF, realW * 0.48f, 1f, 0.94f, 0.72f, ga)
                            drawGlow(cx + realW * 0.34f, ly, zF, realW * 0.48f, 1f, 0.94f, 0.72f, ga)
                        }
                    } else {
                        val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, if (biome.isNight) 0.68f else 0.34f)
                        if (ga > 0.01f) {
                            val ly = ry + (if (isTruck) 0.82f else 0.76f)
                            drawGlow(cx - realW * 0.34f, ly, zF, realW * 0.34f, 1f, 0.16f, 0.16f, ga)
                            drawGlow(cx + realW * 0.34f, ly, zF, realW * 0.34f, 1f, 0.16f, 0.16f, ga)
                        }
                    }
                }
                is DrawEntry.Rival -> {
                    val camAlpha = RashGlSafety.spriteCamAlpha(item.distM, eyeZ)
                    if (camAlpha <= 0.01f) continue
                    val r = state.rivals[item.idx]
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + r.x * MetricDims.ROAD_HALF_W
                    if (r.wrecked) {
                        val elapsed = (3.2f - r.wreckTimer).coerceIn(0f, 3.2f)
                        val side = if (r.vx >= 0f) 1f else -1f
                        val bikeX = cx - side * (elapsed * 0.42f).coerceAtMost(1.35f)
                        val sparkGlow = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.58f * (1f - elapsed * 0.26f).coerceIn(0.15f, 1f))
                        if (sparkGlow > 0.01f) {
                            val spSmooth = RashGlSafety.smoothBeaconWeight(sin(state.raceTimeSec * 12f + r.id))
                            drawGlow(bikeX - side * 0.40f, ry + 0.22f, item.distM - 0.08f, 1.15f, 1f, 0.62f, 0.16f, sparkGlow * spSmooth)
                        }
                    } else {
                        val isLocked = r.id == lockedL || r.id == lockedR
                        if (r.isCop) {
                            val sinV = sin(r.sirenPhase)
                            val wRed = RashGlSafety.smoothBeaconWeight(sinV)
                            val wBlue = RashGlSafety.smoothBeaconWeight(-sinV)
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.58f)
                            if (ga > 0.01f) {
                                val ly = ry + 1.28f
                                drawGlow(cx - 0.10f, ly, item.distM - 0.80f, 0.58f, 1f, 0.18f, 0.26f, ga * wRed)
                                drawGlow(cx + 0.10f, ly, item.distM - 0.80f, 0.58f, 0.18f, 0.32f, 1f, ga * wBlue)
                            }
                        } else if (isLocked) {
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.34f * RashGlSafety.smoothBeaconWeight(sin(state.raceTimeSec * 6f)))
                            if (ga > 0.01f) {
                                drawGlow(cx, ry + 0.90f, item.distM - 0.10f, 1.35f, 1f, 0.82f, 0.28f, ga)
                            }
                        }
                        if ((isLocked || r.hp < r.maxHp) && item.distM < 75f && textures.whiteTex != 0) {
                            val hpFrac = (r.hp.toFloat() / r.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val barW = 1.24f
                            val barH = 0.14f
                            val barY = ry + 1.72f
                            val barZ = item.distM - 0.08f
                            GLES20.glDepthMask(false)
                            drawBillboard(textures.whiteTex, cx, barY, barZ, barW + 0.08f, barH + 0.06f, 0.06f, 0.08f, 0.12f, 0.88f * camAlpha, 0f, 0f, 0f, fogEnabled = 0f)
                            val fillW = barW * hpFrac
                            val fillLeft = cx - barW * 0.5f + fillW * 0.5f
                            val fr = if (r.isCop) 1f else if (hpFrac > 0.45f) 0.38f else 1f
                            val fg = if (r.isCop) 0.25f else if (hpFrac > 0.45f) 0.96f else 0.36f
                            val fb = if (r.isCop) 0.35f else 0.42f
                            drawBillboard(textures.whiteTex, fillLeft, barY + 0.03f, barZ - 0.02f, fillW.coerceAtLeast(0.05f), barH, fr, fg, fb, 0.98f * camAlpha, 0f, 0f, 0f, fogEnabled = 0f)
                            GLES20.glDepthMask(true)
                        }
                    }
                }
                is DrawEntry.Hazard -> {
                    val hz = item.haz
                    val rx = sampleRoadX(item.distM, segLen, segFrac)
                    val ry = sampleRoadY(item.distM, segLen, segFrac)
                    val cx = rx + hz.x * MetricDims.ROAD_HALF_W
                    when (hz.kind) {
                        RoadHazardKind.BARRICADE -> {
                            val sinV = sin(state.raceTimeSec * 4.5f + hz.id)
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.52f)
                            if (ga > 0.01f) {
                                drawGlow(cx - 1.1f, ry + 1.25f, item.distM - 0.1f, 0.65f, 1f, 0.22f, 0.26f, ga * RashGlSafety.smoothBeaconWeight(sinV))
                                drawGlow(cx + 1.1f, ry + 1.25f, item.distM - 0.1f, 0.65f, 0.22f, 0.36f, 1f, ga * RashGlSafety.smoothBeaconWeight(-sinV))
                            }
                        }
                        RoadHazardKind.ROADWORK_ZONE -> {
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.48f * RashGlSafety.smoothBeaconWeight(sin(state.raceTimeSec * 4f + hz.id)))
                            if (ga > 0.01f) drawGlow(cx, ry + 1.25f, item.distM - 0.1f, 0.65f, 1f, 0.78f, 0.22f, ga)
                        }
                        RoadHazardKind.STUNT_RAMP -> {
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.48f)
                            if (ga > 0.01f) drawGlow(cx, ry + 1.08f, item.distM, 1.3f, 0.29f, 0.89f, 1f, ga)
                        }
                        RoadHazardKind.TRAFFIC_SIGNAL -> {
                            val isRed = hz.signalPhase >= 6.0f
                            val isAmb = hz.signalPhase >= 4.5f && !isRed
                            val lr = if (isRed || isAmb) 1f else 0.16f
                            val lg = if (isRed) 0.16f else if (isAmb) 0.78f else 0.94f
                            val lb = if (isRed) 0.24f else 0.35f
                            val ga = RashGlSafety.glowCamAlpha(item.distM, eyeZ, 0.72f)
                            if (ga > 0.01f) {
                                drawGlow(rx - 3.2f, ry + 5.8f, item.distM - 0.15f, 1.6f, lr, lg, lb, ga)
                                drawGlow(rx + 3.2f, ry + 5.8f, item.distM - 0.15f, 1.6f, lr, lg, lb, ga)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Player exhaust nitro flames, braking taillight glow, crash sparks & strike contact spark
        if (!isCockpit) {
            val px = state.playerX * MetricDims.ROAD_HALF_W
            val airLift = state.playerY * 0.9f
            if (state.crashTimer > 0f) {
                val elapsed = (0.95f - state.crashTimer).coerceIn(0f, 0.95f)
                val side = if (state.playerLean >= 0f) 1f else -1f
                val bikeX = px - side * (elapsed * 0.55f).coerceAtMost(0.75f)
                val sparkGlow = RashGlSafety.glowCamAlpha(-0.10f, eyeZ, 0.68f)
                if (sparkGlow > 0.01f) {
                    val sparkFlick = RashGlSafety.smoothBeaconWeight(sin(state.raceTimeSec * 14f))
                    drawGlow(bikeX - side * 0.32f, 0.20f, -0.10f, 0.95f * sparkFlick, 1f, 0.66f, 0.16f, sparkGlow)
                    drawGlow(bikeX, 0.14f, -0.12f, 0.58f * sparkFlick, 1f, 0.96f, 0.80f, sparkGlow * 0.85f)
                }
            } else {
                if (state.isNitroActive) {
                    val flick = 0.88f + abs(sin(state.raceTimeSec * 16f)) * 0.2f
                    drawGlow(px - 0.14f, airLift + 0.56f, -0.92f, 0.44f * flick, 0.30f, 0.88f, 1f, 0.82f)
                    drawGlow(px + 0.14f, airLift + 0.56f, -0.92f, 0.44f * flick, 0.30f, 0.88f, 1f, 0.82f)
                }
                if (state.isBraking) {
                    drawGlow(px, airLift + 0.86f, -0.88f, 0.50f, 1f, 0.14f, 0.14f, 0.85f)
                }
                if (state.shiftFlash > 0.35f) {
                    val bf = ((state.shiftFlash - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    drawGlow(px - 0.14f, airLift + 0.56f, -0.92f, 0.36f * bf, 1f, 0.64f, 0.20f, 0.65f * bf)
                    drawGlow(px + 0.14f, airLift + 0.56f, -0.92f, 0.36f * bf, 1f, 0.64f, 0.20f, 0.65f * bf)
                }
                if (state.attackAnim > 0.2f && state.attackAnim < 0.8f && (state.canStrikeLeft || state.canStrikeRight)) {
                    val burst = 1f - abs(state.attackAnim - 0.5f) * 2f
                    drawGlow(px + state.attackSide * 0.95f, airLift + 1.05f, 0.08f, 0.72f * burst, 1f, 0.82f, 0.38f, 0.78f * burst)
                }
            }
        }

        // NFS 6: Calm, atmospheric police horizon tint & smooth helicopter searchlight shaft!
        GLES20.glDepthMask(false)
        if (state.heatStars >= 1 && !state.calmMode && !state.inTunnel) {
            val strobeWave = sin(state.raceTimeSec * 3.4f)
            val redA = (0.045f + (strobeWave.coerceAtLeast(0f)) * 0.035f)
            val blueA = (0.045f + ((-strobeWave).coerceAtLeast(0f)) * 0.035f)
            val hDist = 118f
            val hRx = sampleRoadX(hDist, segLen, segFrac)
            val hRy = sampleRoadY(hDist, segLen, segFrac) + 8.5f
            drawGlow(hRx - 11f, hRy, hDist, 24f, 1f, 0.18f, 0.26f, redA)
            drawGlow(hRx + 11f, hRy, hDist, 24f, 0.18f, 0.42f, 1f, blueA)
        }
        if (state.heatStars >= 2 && !state.inTunnel) {
            val sDist = 34f
            val sRx = sampleRoadX(sDist, segLen, segFrac)
            val sRy = sampleRoadY(sDist, segLen, segFrac)
            val spotX = sRx + state.chopperSearchX * MetricDims.ROAD_HALF_W
            val heliX = spotX + sin(state.raceTimeSec * 0.9f) * 2.4f
            drawGlow(spotX, sRy + 0.55f, sDist, 6.4f, 0.80f, 0.94f, 1f, 0.30f)
            drawGlow(spotX * 0.72f + heliX * 0.28f, sRy + 3.2f, sDist + 0.4f, 4.8f, 0.78f, 0.93f, 1f, 0.17f)
            drawGlow(spotX * 0.40f + heliX * 0.60f, sRy + 6.6f, sDist + 0.9f, 3.6f, 0.82f, 0.96f, 1f, 0.14f)
            drawGlow(heliX, sRy + 10.6f, sDist + 1.4f, 2.4f, 1f, 1f, 1f, 0.46f)
        }
        GLES20.glDepthMask(true)

        endSpritePass()
    }

    private fun addBatchedProp(x: Float, y: Float, z: Float, side: Int, kind: RashPropKind, scale: Float, segIdx: Int) {
        val baseX = x + side * (MetricDims.ROAD_HALF_W + 2.8f + scale * 1.4f)
        val s = scale.coerceIn(0.7f, 1.6f)
        when (kind) {
            RashPropKind.BILLBOARD -> {
                addSolidQuad(baseX - 0.25f, y, z, baseX + 0.25f, y, z, baseX + 0.25f, y + 4.4f, z, baseX - 0.25f, y + 4.4f, z, 0.22f, 0.24f, 0.28f, 1f, z, z)
                drawQueue.add(DrawEntry.Billboard(z, baseX, y, segIdx))
            }
            RashPropKind.LAMP -> {
                addSolidQuad(baseX - 0.14f, y, z, baseX + 0.14f, y, z, baseX + 0.14f, y + 7.6f, z, baseX - 0.14f, y + 7.6f, z, 0.28f, 0.32f, 0.38f, 1f, z, z)
                addSolidQuad(baseX - side * 1.1f, y + 7.35f, z, baseX - side * 0.5f, y + 7.35f, z, baseX - side * 0.5f, y + 7.75f, z, baseX - side * 1.1f, y + 7.75f, z, 1f, 0.88f, 0.58f, 1f, z, z)
            }
            RashPropKind.PALM, RashPropKind.PINE, RashPropKind.CACTUS -> {
                val h = (if (kind == RashPropKind.CACTUS) 4.8f else 9.5f) * s
                val isPine = kind == RashPropKind.PINE
                val lr = if (isPine) 0.11f else if (kind == RashPropKind.CACTUS) 0.20f else 0.14f
                val lg = if (isPine) 0.26f else if (kind == RashPropKind.CACTUS) 0.36f else 0.35f
                val lb = if (isPine) 0.14f else if (kind == RashPropKind.CACTUS) 0.15f else 0.16f
                addSolidQuad(baseX - 0.26f * s, y, z, baseX + 0.26f * s, y, z, baseX + 0.16f * s, y + h * 0.65f, z, baseX - 0.16f * s, y + h * 0.65f, z, 0.34f, 0.24f, 0.16f, 1f, z, z)
                // Multi-tiered crossed 3D canopy planes so foliage reads organically in perspective
                addSolidQuad(baseX - 2.2f * s, y + h * 0.45f, z, baseX + 2.2f * s, y + h * 0.45f, z, baseX + 0.65f * s, y + h * 0.78f, z, baseX - 0.65f * s, y + h * 0.78f, z, lr, lg, lb, 1f, z, z)
                addSolidQuad(baseX - 1.3f * s, y + h * 0.72f, z, baseX + 1.3f * s, y + h * 0.72f, z, baseX + 0.18f * s, y + h, z, baseX - 0.18f * s, y + h, z, lr * 1.12f, lg * 1.12f, lb * 1.08f, 1f, z, z)
                addSolidQuad(baseX, y + h * 0.46f, z - 1.9f * s, baseX, y + h * 0.46f, z + 1.9f * s, baseX, y + h * 0.85f, z + 0.45f * s, baseX, y + h * 0.85f, z - 0.45f * s, lr * 0.84f, lg * 0.84f, lb * 0.86f, 1f, z + 1.9f * s, z - 1.9f * s)
            }
            RashPropKind.ROCK, RashPropKind.BUTTE -> {
                val h = (if (kind == RashPropKind.BUTTE) 14f else 2.6f) * s
                val w = (if (kind == RashPropKind.BUTTE) 18f else 3.8f) * s
                val d = w * 0.48f
                // Asymmetric 3D stepped rock/butte faces with sun-lit & shaded strata
                addSolidQuad(baseX - w * 0.50f, y, z, baseX + w * 0.46f, y, z, baseX + w * 0.24f, y + h, z - d * 0.15f, baseX - w * 0.28f, y + h * 0.90f, z + d * 0.15f, 0.44f, 0.34f, 0.26f, 1f, z, z)
                addSolidQuad(baseX - w * 0.50f, y, z, baseX - w * 0.18f, y, z - d, baseX - w * 0.10f, y + h * 0.82f, z - d * 0.5f, baseX - w * 0.28f, y + h * 0.90f, z + d * 0.15f, 0.32f, 0.24f, 0.18f, 1f, z, z - d)
                addSolidQuad(baseX + w * 0.46f, y, z, baseX + w * 0.18f, y, z + d, baseX + w * 0.08f, y + h * 0.84f, z + d * 0.4f, baseX + w * 0.24f, y + h, z - d * 0.15f, 0.36f, 0.28f, 0.22f, 1f, z + d, z)
            }
            RashPropKind.SKYSCRAPER_TOWER -> {
                val bldgX = x + side * (MetricDims.ROAD_HALF_W + 9.2f + s * 1.4f)
                val bw = 10.6f * s
                val bd = 12.6f * s
                val bh = 36f * s
                val tint = 0.94f + (segIdx % 3) * 0.04f
                // Full 3D art-deco stepped tower podium + main shaft + setback crown
                addTexturedCityBox(
                    batch = 1, cx = bldgX, y = y + 0.16f, cz = z,
                    w = bw, h = bh * 0.24f, d = bd, side = side,
                    tintR = tint, tintG = tint * 0.96f, tintB = tint * 0.90f, dist = z
                )
                addTexturedCityBox(
                    batch = 1, cx = bldgX + side * 0.6f, y = y + bh * 0.24f, cz = z,
                    w = bw * 0.84f, h = bh * 0.58f, d = bd * 0.84f, side = side,
                    tintR = tint * 0.96f, tintG = tint * 0.95f, tintB = tint * 0.92f, dist = z
                )
                addTexturedCityBox(
                    batch = 0, cx = bldgX + side * 1.0f, y = y + bh * 0.82f, cz = z,
                    w = bw * 0.56f, h = bh * 0.18f, d = bd * 0.60f, side = side,
                    tintR = 0.86f, tintG = 0.92f, tintB = 1.0f, dist = z
                )
                // Spire & red aviation warning beacon
                val spireBaseY = y + bh
                val spireTopY = spireBaseY + 7.2f * s
                addSolidQuad(bldgX + side * 1.0f - 0.16f, spireBaseY, z, bldgX + side * 1.0f + 0.16f, spireBaseY, z, bldgX + side * 1.0f + 0.06f, spireTopY, z, bldgX + side * 1.0f - 0.06f, spireTopY, z, 0.72f, 0.76f, 0.82f, 1f, z, z)
                addSolidQuad(bldgX + side * 1.0f - 0.30f, spireTopY - 0.25f, z, bldgX + side * 1.0f + 0.30f, spireTopY - 0.25f, z, bldgX + side * 1.0f + 0.30f, spireTopY + 0.35f, z, bldgX + side * 1.0f - 0.30f, spireTopY + 0.35f, z, 1.0f, 0.16f, 0.16f, 1f, z, z)
            }
            RashPropKind.SKYSCRAPER_GLASS -> {
                val bldgX = x + side * (MetricDims.ROAD_HALF_W + 9.4f + s * 1.5f)
                val bw = 11.2f * s
                val bd = 13.0f * s
                val bh = 44f * s
                val warmShift = (segIdx % 2) * 0.06f
                addTexturedCityBox(
                    batch = 0, cx = bldgX, y = y + 0.16f, cz = z,
                    w = bw, h = bh * 0.84f, d = bd, side = side,
                    tintR = 0.88f + warmShift, tintG = 0.94f, tintB = 1.00f - warmShift * 0.5f, dist = z
                )
                // Upper modern glass setback crown
                addTexturedCityBox(
                    batch = 0, cx = bldgX + side * 0.8f, y = y + bh * 0.84f, cz = z,
                    w = bw * 0.74f, h = bh * 0.16f, d = bd * 0.72f, side = side,
                    tintR = 0.80f, tintG = 0.90f, tintB = 1.0f, dist = z
                )
                // Architectural rooftop steel trim + antenna
                addSolidQuad(bldgX + side * 0.8f - 0.15f, y + bh, z, bldgX + side * 0.8f + 0.15f, y + bh, z, bldgX + side * 0.8f + 0.08f, y + bh + 6.0f * s, z, bldgX + side * 0.8f - 0.08f, y + bh + 6.0f * s, z, 0.78f, 0.84f, 0.92f, 1f, z, z)
            }
            RashPropKind.BUILDING_COMMERCIAL -> {
                val bldgX = x + side * (MetricDims.ROAD_HALF_W + 8.6f + s * 1.3f)
                val bw = 9.8f * s
                val bd = 12.2f * s
                val bh = 18.5f * s
                val brickTint = if (segIdx % 2 == 0) 0.98f else 0.86f
                addTexturedCityBox(
                    batch = 1, cx = bldgX, y = y + 0.16f, cz = z,
                    w = bw, h = bh, d = bd, side = side,
                    tintR = brickTint, tintG = brickTint * 0.93f, tintB = brickTint * 0.88f, dist = z
                )
                // Street-level awning canopy & glowing storefront strip facing the avenue
                val innerX = bldgX - side * (bw * 0.5f)
                val awningOut = innerX - side * 1.15f
                val zFront = z - bd * 0.5f
                val zBack = z + bd * 0.5f
                val canY = y + 3.8f
                addSolidQuad(innerX, canY, zFront, awningOut, canY - 0.25f, zFront, awningOut, canY - 0.25f, zBack, innerX, canY, zBack, 0.16f, 0.18f, 0.22f, 1f, zFront, zBack)
                addSolidQuad(innerX - side * 0.04f, y + 0.35f, zFront + 0.6f, innerX - side * 0.04f, y + 3.35f, zFront + 0.6f, innerX - side * 0.04f, y + 3.35f, zBack - 0.6f, innerX - side * 0.04f, y + 0.35f, zBack - 0.6f, 0.96f, 0.82f, 0.52f, 1f, zFront, zBack)
            }
            RashPropKind.BUILDING_NEON -> {
                val bldgX = x + side * (MetricDims.ROAD_HALF_W + 9.0f + s * 1.4f)
                val bw = 10.2f * s
                val bd = 12.6f * s
                val bh = 36f * s
                addTexturedCityBox(
                    batch = 2, cx = bldgX, y = y + 0.16f, cz = z,
                    w = bw, h = bh, d = bd, side = side,
                    tintR = 0.96f, tintG = 0.96f, tintB = 1.0f, dist = z
                )
                // Sleek neon vertical edge light strips facing the street
                val innerX = bldgX - side * (bw * 0.5f + 0.08f)
                val zFront = z - bd * 0.5f
                val zBack = z + bd * 0.5f
                val neonR = if (segIdx % 2 == 0) 0.14f else 1.00f
                val neonG = if (segIdx % 2 == 0) 0.90f else 0.20f
                val neonB = if (segIdx % 2 == 0) 1.00f else 0.72f
                addSolidQuad(innerX, y + 0.5f, zFront, innerX, y + 0.5f, zFront + 0.45f, innerX, y + bh, zFront + 0.45f, innerX, y + bh, zFront, neonR, neonG, neonB, 1f, zFront, zFront)
                addSolidQuad(innerX, y + bh - 0.9f, zFront, innerX, y + bh - 0.9f, zBack, innerX, y + bh + 0.1f, zBack, innerX, y + bh + 0.1f, zFront, neonR, neonG, neonB, 1f, zBack, zFront)
            }
            else -> Unit
        }
    }

    private fun drawSkyPass(state: RashUiState, biome: RashBiome, fogR: Float, fogG: Float, fogB: Float) {
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg)
        val tex = textures.getSkyTex(state.selectedTrackIndex)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(kTex, 0)
        GLES20.glUniform3f(kFogColor, fogR, fogG, fogB)
        GLES20.glUniform3f(kSunColor, biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
        GLES20.glUniform1f(kSunX, (0.5f + state.skyOffset * 0.08f).coerceIn(0.22f, 0.78f))
        GLES20.glUniform1f(kSunY, 0.68f)
        // Track 0 (Manhattan) and Track 3 (Neo-Manhattan night) already contain photorealistic horizon lighting.
        GLES20.glUniform1f(kShowSun, if (biome.isNight || state.selectedTrackIndex == 0) 0f else 1f)
        GLES20.glUniform1f(kLightning, if (state.calmMode) 0f else state.lightningFlash)
        GLES20.glUniform1f(kInTunnel, if (state.inTunnel) 1f else 0f)

        val uShift = ((state.skyOffset * 0.06f) - state.playerX * 0.03f).coerceIn(-0.14f, 0.14f)
        val u0 = 0.14f + uShift
        val u1 = 0.86f + uShift
        val hy = -1.15f
        // Map sky vertically so distant horizon silhouettes (v ~ 0.88) sit near y_ndc = +0.05..+0.12
        // while GL_CLAMP_TO_EDGE extends v > 1.0 cleanly to the dark bottom edge (zero white void!).
        val vBot = if (state.selectedTrackIndex == 0 || state.selectedTrackIndex == 3) 1.68f else 1.28f
        var i = 0
        skyArr[i++] = -1.15f; skyArr[i++] = 1.15f; skyArr[i++] = u0; skyArr[i++] = 0f
        skyArr[i++] = -1.15f; skyArr[i++] = hy; skyArr[i++] = u0; skyArr[i++] = vBot
        skyArr[i++] = 1.15f; skyArr[i++] = 1.15f; skyArr[i++] = u1; skyArr[i++] = 0f
        skyArr[i++] = 1.15f; skyArr[i++] = 1.15f; skyArr[i++] = u1; skyArr[i++] = 0f
        skyArr[i++] = -1.15f; skyArr[i++] = hy; skyArr[i++] = u0; skyArr[i++] = vBot
        skyArr[i++] = 1.15f; skyArr[i++] = hy; skyArr[i++] = u1; skyArr[i] = vBot
        skyBuf.position(0); skyBuf.put(skyArr, 0, 24); skyBuf.position(0)
        GLES20.glEnableVertexAttribArray(kPos)
        GLES20.glEnableVertexAttribArray(kUv)
        GLES20.glVertexAttribPointer(kPos, 2, GLES20.GL_FLOAT, false, 16, skyBuf)
        skyBuf.position(2)
        GLES20.glVertexAttribPointer(kUv, 2, GLES20.GL_FLOAT, false, 16, skyBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(kPos)
        GLES20.glDisableVertexAttribArray(kUv)
    }

    private fun flushSolidBatch(
        fogR: Float, fogG: Float, fogB: Float,
        sunR: Float, sunG: Float, sunB: Float,
        fogScale: Float
    ) {
        val verts = solidFloatCount / 8
        if (verts <= 0) return
        GLES20.glDisable(GLES20.GL_BLEND)
        solidBuf.position(0); solidBuf.put(solidArr, 0, solidFloatCount); solidBuf.position(0)
        GLES20.glUseProgram(solidProg)
        GLES20.glUniformMatrix4fv(sMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(sFogColor, fogR, fogG, fogB)
        GLES20.glUniform3f(sSunColor, sunR, sunG, sunB)
        GLES20.glUniform1f(sFogScale, fogScale)
        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glEnableVertexAttribArray(sColor)
        GLES20.glEnableVertexAttribArray(sDist)
        GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, 32, solidBuf)
        solidBuf.position(3)
        GLES20.glVertexAttribPointer(sColor, 4, GLES20.GL_FLOAT, false, 32, solidBuf)
        solidBuf.position(7)
        GLES20.glVertexAttribPointer(sDist, 1, GLES20.GL_FLOAT, false, 32, solidBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, verts)
        GLES20.glDisableVertexAttribArray(sPos)
        GLES20.glDisableVertexAttribArray(sColor)
        GLES20.glDisableVertexAttribArray(sDist)
    }

    private fun flushCityBatch(
        arr: FloatArray, buf: FloatBuffer, floatCount: Int, texId: Int, glassReflect: Float,
        camX: Float, camY: Float, camZ: Float,
        sunDirX: Float, sunDirY: Float, sunDirZ: Float,
        sunR: Float, sunG: Float, sunB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        fogR: Float, fogG: Float, fogB: Float,
        fogScale: Float, isNight: Float
    ) {
        val verts = floatCount / 12
        if (verts <= 0 || texId == 0) return
        GLES20.glDisable(GLES20.GL_BLEND)
        buf.position(0); buf.put(arr, 0, floatCount); buf.position(0)
        GLES20.glUseProgram(cityProg)
        GLES20.glUniformMatrix4fv(cMvp, 1, false, vpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(cTex, 0)
        GLES20.glUniform3f(cCamPos, camX, camY, camZ)
        GLES20.glUniform3f(cSunDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(cSunColor, sunR, sunG, sunB)
        GLES20.glUniform3f(cSkyHorizon, skyR, skyG, skyB)
        GLES20.glUniform3f(cFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(cFogScale, fogScale)
        GLES20.glUniform1f(cNight, isNight)
        GLES20.glUniform1f(cGlassReflect, glassReflect)

        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glEnableVertexAttribArray(cUv)
        GLES20.glEnableVertexAttribArray(cNormal)
        GLES20.glEnableVertexAttribArray(cTint)
        GLES20.glEnableVertexAttribArray(cDist)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 48, buf)
        buf.position(3)
        GLES20.glVertexAttribPointer(cUv, 2, GLES20.GL_FLOAT, false, 48, buf)
        buf.position(5)
        GLES20.glVertexAttribPointer(cNormal, 3, GLES20.GL_FLOAT, false, 48, buf)
        buf.position(8)
        GLES20.glVertexAttribPointer(cTint, 3, GLES20.GL_FLOAT, false, 48, buf)
        buf.position(11)
        GLES20.glVertexAttribPointer(cDist, 1, GLES20.GL_FLOAT, false, 48, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, verts)
        GLES20.glDisableVertexAttribArray(cPos)
        GLES20.glDisableVertexAttribArray(cUv)
        GLES20.glDisableVertexAttribArray(cNormal)
        GLES20.glDisableVertexAttribArray(cTint)
        GLES20.glDisableVertexAttribArray(cDist)
    }

    private fun addTexturedCityBox(
        batch: Int, cx: Float, y: Float, cz: Float,
        w: Float, h: Float, d: Float, side: Int,
        tintR: Float, tintG: Float, tintB: Float, dist: Float
    ) {
        val bLeft = cx - w * 0.5f
        val bRight = cx + w * 0.5f
        val zFront = cz - d * 0.5f
        val zBack = cz + d * 0.5f
        val yTop = y + h
        val uFront = (w / 10.5f).coerceAtLeast(1f)
        val uSide = (d / 10.5f).coerceAtLeast(1f)
        val vHeight = (h / 11.5f).coerceAtLeast(1f)

        // Front facade facing approaching camera (-Z normal)
        addCityQuad(
            batch,
            bLeft, y, zFront, 0f, vHeight,
            bRight, y, zFront, uFront, vHeight,
            bRight, yTop, zFront, uFront, 0f,
            bLeft, yTop, zFront, 0f, 0f,
            0f, 0f, -1f, tintR, tintG, tintB, dist, dist
        )
        // Primary street-facing side wall (normal pointing inward toward avenue!)
        val innerX = if (side < 0) bRight else bLeft
        val nx = if (side < 0) 1f else -1f
        addCityQuad(
            batch,
            innerX, y, zFront, 0f, vHeight,
            innerX, y, zBack, uSide, vHeight,
            innerX, yTop, zBack, uSide, 0f,
            innerX, yTop, zFront, 0f, 0f,
            nx, 0f, 0f, tintR, tintG, tintB, dist, (dist + d).coerceAtLeast(0f)
        )
        // Subtle dark roof cap / parapet to anchor tower silhouette cleanly
        addSolidQuad(
            bLeft, yTop, zFront, bRight, yTop, zFront,
            bRight, yTop, zBack, bLeft, yTop, zBack,
            0.14f, 0.16f, 0.20f, 1f, zFront, zBack
        )
    }

    private fun addCityQuad(
        batch: Int,
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        tr: Float, tg: Float, tb: Float, d0: Float, d1: Float
    ) {
        val arr: FloatArray
        val startIdx: Int
        when (batch) {
            0 -> { arr = glassArr; startIdx = glassFloatCount }
            1 -> { arr = decoArr; startIdx = decoFloatCount }
            else -> { arr = cyberArr; startIdx = cyberFloatCount }
        }
        if (startIdx + 72 > maxCityFloats) return
        var i = startIdx
        // Tri 1: 0,1,2
        arr[i++] = x0; arr[i++] = y0; arr[i++] = z0; arr[i++] = u0; arr[i++] = v0; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d0
        arr[i++] = x1; arr[i++] = y1; arr[i++] = z1; arr[i++] = u1; arr[i++] = v1; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d0
        arr[i++] = x2; arr[i++] = y2; arr[i++] = z2; arr[i++] = u2; arr[i++] = v2; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d1
        // Tri 2: 0,2,3
        arr[i++] = x0; arr[i++] = y0; arr[i++] = z0; arr[i++] = u0; arr[i++] = v0; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d0
        arr[i++] = x2; arr[i++] = y2; arr[i++] = z2; arr[i++] = u2; arr[i++] = v2; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d1
        arr[i++] = x3; arr[i++] = y3; arr[i++] = z3; arr[i++] = u3; arr[i++] = v3; arr[i++] = nx; arr[i++] = ny; arr[i++] = nz; arr[i++] = tr; arr[i++] = tg; arr[i++] = tb; arr[i++] = d1
        when (batch) {
            0 -> glassFloatCount = i
            1 -> decoFloatCount = i
            else -> cyberFloatCount = i
        }
    }

    private fun drawRoadBatch(
        floatCount: Int, state: RashUiState, biome: RashBiome,
        fogR: Float, fogG: Float, fogB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        camX: Float, camY: Float, camZ: Float,
        sunDirX: Float, sunDirY: Float, sunDirZ: Float,
        fogScale: Float
    ) {
        if (floatCount <= 0) return
        GLES20.glDisable(GLES20.GL_BLEND)
        roadBuf.position(0); roadBuf.put(roadArr, 0, floatCount); roadBuf.position(0)
        GLES20.glUseProgram(roadProg)
        GLES20.glUniformMatrix4fv(rMvp, 1, false, vpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.asphaltTex)
        GLES20.glUniform1i(rTex, 0)
        // Subtle biome color tint over the neutral mipmapped asphalt texture
        val tr = (0.72f + biome.roadA.red * 0.9f).coerceIn(0.6f, 1.3f)
        val tg = (0.72f + biome.roadA.green * 0.9f).coerceIn(0.6f, 1.3f)
        val tb = (0.72f + biome.roadA.blue * 0.9f).coerceIn(0.6f, 1.35f)
        GLES20.glUniform3f(rTint, tr, tg, tb)
        GLES20.glUniform3f(rSunColor, biome.sunColor.red, biome.sunColor.green, biome.sunColor.blue)
        GLES20.glUniform3f(rFogColor, fogR, fogG, fogB)
        GLES20.glUniform3f(rSkyHorizon, skyR, skyG, skyB)
        GLES20.glUniform3f(rCamPos, camX, camY, camZ)
        GLES20.glUniform3f(rSunDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform1f(rFogScale, fogScale)
        GLES20.glUniform1f(rWet, if (biome.wetAsphalt) 1f else 0f)
        GLES20.glUniform1f(rNight, if (biome.isNight) 1f else 0f)
        GLES20.glUniform1f(rFinishZ, state.trackLength)
        GLES20.glUniform1f(rPlayerX, state.playerX)
        GLES20.glUniform1f(rLightning, if (state.calmMode) 0f else state.lightningFlash)
        GLES20.glUniform1f(rChopperX, state.chopperSearchX)
        GLES20.glUniform1f(rChopperActive, if (state.heatStars >= 2 && !state.inTunnel) 1f else 0f)
        GLES20.glEnableVertexAttribArray(rPos)
        GLES20.glEnableVertexAttribArray(rUv)
        GLES20.glEnableVertexAttribArray(rDist)
        GLES20.glEnableVertexAttribArray(rFlags)
        GLES20.glVertexAttribPointer(rPos, 3, GLES20.GL_FLOAT, false, 28, roadBuf)
        roadBuf.position(3)
        GLES20.glVertexAttribPointer(rUv, 2, GLES20.GL_FLOAT, false, 28, roadBuf)
        roadBuf.position(5)
        GLES20.glVertexAttribPointer(rDist, 1, GLES20.GL_FLOAT, false, 28, roadBuf)
        roadBuf.position(6)
        GLES20.glVertexAttribPointer(rFlags, 1, GLES20.GL_FLOAT, false, 28, roadBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, floatCount / 7)
        GLES20.glDisableVertexAttribArray(rPos)
        GLES20.glDisableVertexAttribArray(rUv)
        GLES20.glDisableVertexAttribArray(rDist)
        GLES20.glDisableVertexAttribArray(rFlags)
    }

    private fun beginSpritePass(fogR: Float, fogG: Float, fogB: Float, fogScale: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glUseProgram(spriteProg)
        GLES20.glUniformMatrix4fv(spMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(spFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(spFogScale, fogScale)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(spTex, 0)
        GLES20.glEnableVertexAttribArray(spPos)
        GLES20.glEnableVertexAttribArray(spUv)
        GLES20.glEnableVertexAttribArray(spDist)
        spritePassBound = true
        boundTexId = -1
        blendAdditive = false
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun endSpritePass() {
        if (!spritePassBound) return
        setAdditive(false)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisableVertexAttribArray(spPos)
        GLES20.glDisableVertexAttribArray(spUv)
        GLES20.glDisableVertexAttribArray(spDist)
        spritePassBound = false
    }

    private fun setSpriteTex(texId: Int) {
        if (texId != boundTexId) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundTexId = texId
        }
    }

    private fun setAdditive(additive: Boolean) {
        if (additive != blendAdditive) {
            if (additive) GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            else GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            blendAdditive = additive
        }
    }

    private fun drawBillboard(
        texId: Int, cx: Float, groundY: Float, z: Float, w: Float, h: Float,
        tr: Float, tg: Float, tb: Float, ta: Float, ar: Float, ag: Float, ab: Float,
        fogEnabled: Float, flipX: Boolean = false
    ) {
        if (texId == 0) return
        val u0 = if (flipX) 1f else 0f
        val u1 = if (flipX) 0f else 1f
        val hw = w * 0.5f
        setSpriteTex(texId)
        setAdditive(false)
        GLES20.glUniform4f(spTint, tr, tg, tb, ta)
        GLES20.glUniform3f(spAdd, ar, ag, ab)
        GLES20.glUniform1f(spFogEnabled, fogEnabled)
        putQuadAndDraw(cx - hw, groundY + h, z, u0, 0f, cx - hw, groundY, z, u0, 1f, cx + hw, groundY + h, z, u1, 0f, cx + hw, groundY, z, u1, 1f, z)
    }

    private fun drawBillboardRotated(
        texId: Int, cx: Float, groundY: Float, z: Float, w: Float, h: Float, deg: Float,
        pivotFracY: Float = 0.14f, pivotFracX: Float = 0.5f, ar: Float = 0f, ag: Float = 0f, ab: Float = 0f,
        fogEnabled: Float = 0f, flipX: Boolean = false, alpha: Float = 1f
    ) {
        if (texId == 0) return
        val rad = Math.toRadians(deg.toDouble())
        val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
        val leftW = w * pivotFracX
        val rightW = w - leftW
        val px = cx
        val py = groundY + h * pivotFracY
        val u0 = if (flipX) 1f else 0f
        val u1 = if (flipX) 0f else 1f
        val xTL = px - leftW * cs - (groundY + h - py) * sn; val yTL = py - leftW * sn + (groundY + h - py) * cs
        val xBL = px - leftW * cs - (groundY - py) * sn; val yBL = py - leftW * sn + (groundY - py) * cs
        val xTR = px + rightW * cs - (groundY + h - py) * sn; val yTR = py + rightW * sn + (groundY + h - py) * cs
        val xBR = px + rightW * cs - (groundY - py) * sn; val yBR = py + rightW * sn + (groundY - py) * cs
        setSpriteTex(texId)
        setAdditive(false)
        GLES20.glUniform4f(spTint, 1f, 1f, 1f, alpha.coerceIn(0f, 1f))
        GLES20.glUniform3f(spAdd, ar, ag, ab)
        GLES20.glUniform1f(spFogEnabled, fogEnabled)
        putQuadAndDraw(xTL, yTL, z, u0, 0f, xBL, yBL, z, u0, 1f, xTR, yTR, z, u1, 0f, xBR, yBR, z, u1, 1f, z)
    }

    private fun drawGroundDecal(
        texId: Int, cx: Float, y: Float, cz: Float, w: Float, len: Float,
        r: Float, g: Float, b: Float, a: Float, additive: Boolean = false
    ) {
        if (texId == 0) return
        val hw = w * 0.5f; val hl = len * 0.5f
        setSpriteTex(texId)
        setAdditive(additive)
        GLES20.glUniform4f(spTint, r, g, b, a)
        GLES20.glUniform3f(spAdd, 0f, 0f, 0f)
        GLES20.glUniform1f(spFogEnabled, 0f)
        putQuadAndDraw(cx - hw, y, cz + hl, 0f, 0f, cx - hw, y, cz - hl, 0f, 1f, cx + hw, y, cz + hl, 1f, 0f, cx + hw, y, cz - hl, 1f, 1f, cz)
    }

    private fun drawGlow(cx: Float, cy: Float, cz: Float, size: Float, r: Float, g: Float, b: Float, a: Float) {
        val h = size * 0.5f
        GLES20.glDepthMask(false)
        setSpriteTex(textures.glowTex)
        setAdditive(true)
        GLES20.glUniform4f(spTint, r, g, b, a)
        GLES20.glUniform3f(spAdd, 0f, 0f, 0f)
        GLES20.glUniform1f(spFogEnabled, 0f)
        putQuadAndDraw(cx - h, cy + h, cz, 0f, 0f, cx - h, cy - h, cz, 0f, 1f, cx + h, cy + h, cz, 1f, 0f, cx + h, cy - h, cz, 1f, 1f, cz)
        GLES20.glDepthMask(true)
    }

    private fun putQuadAndDraw(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        d: Float
    ) {
        var i = 0
        quadArr[i++] = x0; quadArr[i++] = y0; quadArr[i++] = z0; quadArr[i++] = u0; quadArr[i++] = v0; quadArr[i++] = d
        quadArr[i++] = x1; quadArr[i++] = y1; quadArr[i++] = z1; quadArr[i++] = u1; quadArr[i++] = v1; quadArr[i++] = d
        quadArr[i++] = x2; quadArr[i++] = y2; quadArr[i++] = z2; quadArr[i++] = u2; quadArr[i++] = v2; quadArr[i++] = d
        quadArr[i++] = x2; quadArr[i++] = y2; quadArr[i++] = z2; quadArr[i++] = u2; quadArr[i++] = v2; quadArr[i++] = d
        quadArr[i++] = x1; quadArr[i++] = y1; quadArr[i++] = z1; quadArr[i++] = u1; quadArr[i++] = v1; quadArr[i++] = d
        quadArr[i++] = x3; quadArr[i++] = y3; quadArr[i++] = z3; quadArr[i++] = u3; quadArr[i++] = v3; quadArr[i] = d
        quadBuf.position(0); quadBuf.put(quadArr, 0, 36); quadBuf.position(0)
        GLES20.glVertexAttribPointer(spPos, 3, GLES20.GL_FLOAT, false, 24, quadBuf)
        quadBuf.position(3)
        GLES20.glVertexAttribPointer(spUv, 2, GLES20.GL_FLOAT, false, 24, quadBuf)
        quadBuf.position(5)
        GLES20.glVertexAttribPointer(spDist, 1, GLES20.GL_FLOAT, false, 24, quadBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
    }

    private fun putRoad(idx: Int, x: Float, y: Float, z: Float, u: Float, v: Float, d: Float, f: Float): Int {
        if (idx + 7 > maxRoadFloats) return idx
        var i = idx
        roadArr[i++] = x; roadArr[i++] = y; roadArr[i++] = z
        roadArr[i++] = u; roadArr[i++] = v; roadArr[i++] = d; roadArr[i++] = f
        return i
    }

    private fun addSolidQuad(
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float, dFar: Float, dNear: Float
    ) {
        if (solidFloatCount + 48 > maxSolidFloats) return
        var i = solidFloatCount
        solidArr[i++] = x0; solidArr[i++] = y0; solidArr[i++] = z0; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dFar
        solidArr[i++] = x1; solidArr[i++] = y1; solidArr[i++] = z1; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dFar
        solidArr[i++] = x2; solidArr[i++] = y2; solidArr[i++] = z2; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dNear
        solidArr[i++] = x0; solidArr[i++] = y0; solidArr[i++] = z0; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dFar
        solidArr[i++] = x2; solidArr[i++] = y2; solidArr[i++] = z2; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dNear
        solidArr[i++] = x3; solidArr[i++] = y3; solidArr[i++] = z3; solidArr[i++] = r; solidArr[i++] = g; solidArr[i++] = b; solidArr[i++] = a; solidArr[i++] = dNear
        solidFloatCount = i
    }

    private fun sampleRoadX(distM: Float, segLen: Float, segFrac: Float): Float {
        val f = (distM / segLen + segFrac).coerceIn(0f, maxNodes.toFloat())
        val lo = f.toInt().coerceIn(0, maxNodes)
        val hi = (lo + 1).coerceAtMost(maxNodes)
        return nodeX[lo] + (nodeX[hi] - nodeX[lo]) * (f - lo)
    }

    private fun sampleRoadY(distM: Float, segLen: Float, segFrac: Float): Float {
        val f = (distM / segLen + segFrac).coerceIn(0f, maxNodes.toFloat())
        val lo = f.toInt().coerceIn(0, maxNodes)
        val hi = (lo + 1).coerceAtMost(maxNodes)
        return nodeY[lo] + (nodeY[hi] - nodeY[lo]) * (f - lo)
    }

    private fun allocBuf(floatCount: Int): FloatBuffer =
        ByteBuffer.allocateDirect(floatCount * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    internal data class CameraPreset(
        val camZ: Float,
        val camH: Float,
        val fov: Float,
        val lookDist: Float,
        val lookDrop: Float,
        val rollMult: Float
    )

    companion object {
        internal fun cameraPresetFor(view: RashCameraView): CameraPreset = when (view) {
            RashCameraView.CHASE -> CameraPreset(camZ = 4.55f, camH = 2.15f, fov = 60f, lookDist = 28f, lookDrop = 2.40f, rollMult = 1.3f)
            RashCameraView.LOW -> CameraPreset(camZ = 3.35f, camH = 1.52f, fov = 66f, lookDist = 30f, lookDrop = 0.90f, rollMult = 2.4f)
            RashCameraView.HELMET -> CameraPreset(camZ = 0.50f, camH = 1.38f, fov = 64f, lookDist = 36f, lookDrop = 0.90f, rollMult = 5.4f)
            RashCameraView.AERIAL -> CameraPreset(camZ = 6.80f, camH = 3.65f, fov = 62f, lookDist = 20f, lookDrop = 4.10f, rollMult = 0.5f)
        }
    }
}
