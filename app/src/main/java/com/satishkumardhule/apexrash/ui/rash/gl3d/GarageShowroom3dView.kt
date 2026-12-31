package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.satishkumardhule.apexrash.rash.NitroFlameSpec
import com.satishkumardhule.apexrash.rash.PaintFinishType
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashMonetizationCatalog
import com.satishkumardhule.apexrash.rash.UnderglowSpec
import com.satishkumardhule.apexrash.rash.VehicleClass
import com.satishkumardhule.apexrash.rash.VehiclePaintSpec
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive 360-degree OpenGL ES 3.0 Garage Turntable Showroom displaying
 * the player's equipped vehicle mesh, finish/paint, underglow halo, GT wing,
 * service kits, dyno wheel spin, custom vanity plate, and rev exhaust flames.
 */
@Composable
fun GarageShowroom3dView(
    bike: RashBikeSpec,
    paintSpec: VehiclePaintSpec,
    underglowSpec: UnderglowSpec,
    nitroFlameSpec: NitroFlameSpec,
    vanityPlateText: String,
    revSeq: Int,
    modifier: Modifier = Modifier
) {
    val isRobolectric = remember {
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true)
    }

    if (isRobolectric) {
        RobolectricShowroomFallback(
            paintColor = if (paintSpec.finishType == PaintFinishType.STOCK) bike.primaryColor else Color(paintSpec.colorLong),
            underglowColor = if (underglowSpec.intensity > 0f) Color(underglowSpec.colorLong) else Color(0xFF3FD8FF),
            modifier = modifier
        )
        return
    }

    val renderer = remember { GarageShowroomRenderer() }

    LaunchedEffect(bike.id, paintSpec.id, underglowSpec.id, nitroFlameSpec.id, vanityPlateText) {
        renderer.updateSpec(
            bike = bike,
            paint = paintSpec,
            underglow = underglowSpec,
            nitroFlame = nitroFlameSpec,
            plateText = vanityPlateText
        )
    }

    LaunchedEffect(revSeq) {
        if (revSeq > 0) {
            renderer.triggerRev()
        }
    }

    val glViewHolder = remember { arrayOfNulls<GarageShowroomGlView>(1) }

    DisposableEffect(Unit) {
        onDispose {
            glViewHolder[0]?.onPause()
            glViewHolder[0] = null
        }
    }

    AndroidView(
        factory = { ctx ->
            GarageShowroomGlView(ctx, renderer).also { view ->
                glViewHolder[0] = view
            }
        },
        update = { view ->
            glViewHolder[0] = view
        },
        modifier = modifier
    )
}

@Composable
private fun RobolectricShowroomFallback(
    paintColor: Color,
    underglowColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A2438),
                        Color(0xFF0A0E17)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.72f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(underglowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.36f
                ),
                topLeft = Offset(cx - size.width * 0.36f, cy - size.height * 0.14f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.72f, size.height * 0.28f)
            )
            drawCircle(
                color = paintColor.copy(alpha = 0.24f),
                radius = min(size.width, size.height) * 0.22f,
                center = Offset(cx, cy - size.height * 0.16f)
            )
        }
    }
}

private class GarageShowroomGlView(
    context: Context,
    private val renderer: GarageShowroomRenderer
) : GLSurfaceView(context) {
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                renderer.setUserDragging(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y
                renderer.addOrbitDelta(dx * 0.45f, dy * 0.18f)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                renderer.setUserDragging(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

private class GarageShowroomRenderer : GLSurfaceView.Renderer {

    @Volatile private var currentBike: RashBikeSpec = com.satishkumardhule.apexrash.rash.RashCatalog.bikes.first()
    @Volatile private var currentPaint: VehiclePaintSpec = RashMonetizationCatalog.paintById("stock")
    @Volatile private var currentUnderglow: UnderglowSpec = RashMonetizationCatalog.underglowById("none")
    @Volatile private var currentNitroFlame: NitroFlameSpec = RashMonetizationCatalog.nitroFlameById("cyan_plasma")
    @Volatile private var desiredPlateText: String = "APEX 01"
    private var uploadedPlateText: String = ""

    @Volatile private var orbitYawDeg = -34f
    @Volatile private var orbitPitchDeg = 14f
    @Volatile private var userDragging = false
    @Volatile private var revIntensity = 0f

    private var lastFrameNs = 0L
    private var wheelAngleDeg = 0f
    private var ambientTime = 0f

    // GL handles
    private var studioProg = 0
    private var glowProg = 0
    private var uMvp = 0
    private var uModel = 0
    private var uCamPos = 0
    private var uTint = 0
    private var uMetallic = 0
    private var uEmissive = 0
    private var uUseTex = 0

    private var uGlowMvp = 0
    private var uGlowColor = 0

    private var plateTex = 0
    private var shadowTex = 0
    private var bloomTex = 0

    private lateinit var sedan: SedanMeshSet
    private lateinit var sportsCoupe: SedanMeshSet
    private lateinit var muscleCar: SedanMeshSet
    private lateinit var suvVehicle: SedanMeshSet
    private lateinit var pickupTruck: SedanMeshSet
    private lateinit var cargoVan: SedanMeshSet
    private lateinit var boxTruck: SedanMeshSet
    private lateinit var policeKit: PoliceKitMeshSet
    private lateinit var taxiKit: TaxiKitMeshSet
    private lateinit var gtWing: GlMesh
    private lateinit var flameCone: GlMesh
    private lateinit var turntableDisk: GlMesh
    private lateinit var floorQuad: GlMesh

    private val projM = FloatArray(16)
    private val viewM = FloatArray(16)
    private val modelM = FloatArray(16)
    private val vpM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private var aspect = 1.6f

    fun updateSpec(
        bike: RashBikeSpec,
        paint: VehiclePaintSpec,
        underglow: UnderglowSpec,
        nitroFlame: NitroFlameSpec,
        plateText: String
    ) {
        currentBike = bike
        currentPaint = paint
        currentUnderglow = underglow
        currentNitroFlame = nitroFlame
        desiredPlateText = plateText.ifBlank { "APEX 01" }
    }

    fun triggerRev() {
        revIntensity = 1.0f
    }

    fun setUserDragging(dragging: Boolean) {
        userDragging = dragging
    }

    fun addOrbitDelta(dyaw: Float, dpitch: Float) {
        orbitYawDeg = (orbitYawDeg + dyaw) % 360f
        orbitPitchDeg = (orbitPitchDeg + dpitch).coerceIn(5f, 34f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.045f, 0.062f, 0.098f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        buildShaders()

        sedan = GlMeshFactory.buildVintageSedan()
        sportsCoupe = GlMeshFactory.buildSportsCoupe()
        muscleCar = GlMeshFactory.buildMuscleCar()
        suvVehicle = GlMeshFactory.buildSuv()
        pickupTruck = GlMeshFactory.buildPickupTruck()
        cargoVan = GlMeshFactory.buildCargoVan()
        boxTruck = GlMeshFactory.buildBoxTruck()
        policeKit = GlMeshFactory.buildPoliceInterceptorKit()
        taxiKit = GlMeshFactory.buildTaxiKit()
        gtWing = GlMeshFactory.buildGtWing()
        flameCone = GlMeshFactory.buildExhaustFlameCone()
        turntableDisk = buildTurntableMesh()
        floorQuad = buildFloorQuadMesh()

        shadowTex = GlTextures.createContactShadowTexture()
        bloomTex = GlTextures.createBloomGlowTexture()
        uploadedPlateText = desiredPlateText
        plateTex = GlTextures.createLicensePlateTexture(uploadedPlateText)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projM, 0, 38f, aspect, 0.4f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        ambientTime += dt

        if (uploadedPlateText != desiredPlateText) {
            if (plateTex != 0) {
                GLES30.glDeleteTextures(1, intArrayOf(plateTex), 0)
            }
            uploadedPlateText = desiredPlateText
            plateTex = GlTextures.createLicensePlateTexture(uploadedPlateText)
        }

        if (!userDragging) {
            orbitYawDeg = (orbitYawDeg + dt * 15.5f) % 360f
        }
        if (revIntensity > 0f) {
            revIntensity = (revIntensity - dt * 0.85f).coerceAtLeast(0f)
        }
        val dynoRpmDeg = 220f + revIntensity * 980f
        wheelAngleDeg = (wheelAngleDeg + dynoRpmDeg * dt) % 360f

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val yawRad = Math.toRadians(orbitYawDeg.toDouble())
        val pitchRad = Math.toRadians(orbitPitchDeg.toDouble())
        val camDist = 6.95f
        val cx = (camDist * cos(pitchRad) * sin(yawRad)).toFloat()
        val cy = (camDist * sin(pitchRad) + 0.52f).toFloat()
        val cz = (camDist * cos(pitchRad) * cos(yawRad)).toFloat()

        Matrix.setLookAtM(viewM, 0, cx, cy, cz, 0f, 0.58f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0)

        val bike = currentBike
        val paint = currentPaint
        val glow = currentUnderglow
        val flame = currentNitroFlame
        val isPolice = bike.isPoliceLivery || bike.vehicleClass == VehicleClass.INTERCEPTOR
        val isTaxi = bike.isTaxiLivery || bike.vehicleClass == VehicleClass.TAXI
        val hasGtWing = bike.hasWing ||
            bike.vehicleClass == VehicleClass.SPORTS ||
            bike.vehicleClass == VehicleClass.HYPERCAR

        val meshSet = when (bike.id) {
            3, 6, 8 -> boxTruck
            4, 13 -> cargoVan
            7 -> pickupTruck
            9 -> suvVehicle
            10, 12 -> muscleCar
            2, 5, 11, 15, 17 -> sportsCoupe
            else -> sedan
        }

        val bodyRgb = if (paint.finishType == PaintFinishType.STOCK) {
            floatArrayOf(bike.primaryColor.red, bike.primaryColor.green, bike.primaryColor.blue)
        } else {
            RashMonetizationCatalog.argbToRgbFloats(paint.colorLong)
        }
        val glowRgb = if (glow.intensity > 0f) {
            RashMonetizationCatalog.argbToRgbFloats(glow.colorLong)
        } else {
            floatArrayOf(0.18f, 0.72f, 1.0f)
        }

        // Draw studio turntable floor plinth
        GLES30.glUseProgram(studioProg)
        GLES30.glUniform3f(uCamPos, cx, cy, cz)
        Matrix.setIdentityM(modelM, 0)
        drawShowroomMesh(
            turntableDisk,
            tintR = 0.24f + glowRgb[0] * 0.08f,
            tintG = 0.28f + glowRgb[1] * 0.08f,
            tintB = 0.36f + glowRgb[2] * 0.12f,
            metallic = 0.65f,
            emissive = 0f,
            useTex = false
        )

        // Rev squat + vibration
        val revVibeY = if (revIntensity > 0f) {
            sin(ambientTime * 46f) * 0.012f * revIntensity
        } else 0f
        val revSquatPitch = revIntensity * 1.45f

        val carMat = FloatArray(16)
        Matrix.setIdentityM(carMat, 0)
        Matrix.translateM(carMat, 0, 0f, 0.04f + revVibeY, 0f)
        Matrix.rotateM(carMat, 0, revSquatPitch, 1f, 0f, 0f)

        val metallic = if (paint.finishType == PaintFinishType.STOCK) {
            if (bike.vehicleClass == VehicleClass.HYPERCAR || bike.vehicleClass == VehicleClass.SPORTS) 0.55f else 0.32f
        } else {
            paint.finishType.metallicBoost
        }

        // Car Body Paint
        System.arraycopy(carMat, 0, modelM, 0, 16)
        drawShowroomMesh(meshSet.bodyPaint, bodyRgb[0], bodyRgb[1], bodyRgb[2], metallic, 0f, false)
        meshSet.roofPaint?.let { roof ->
            val roofTint = if (paint.finishType == PaintFinishType.STOCK) floatArrayOf(1f, 0.96f, 0.90f) else bodyRgb
            drawShowroomMesh(roof, roofTint[0], roofTint[1], roofTint[2], metallic * 0.7f, 0f, false)
        }
        drawShowroomMesh(meshSet.glass, 0.14f, 0.18f, 0.24f, 0.85f, 0f, false)
        drawShowroomMesh(meshSet.trim, 0.86f, 0.89f, 0.93f, 0.90f, 0f, false)
        meshSet.interior?.let { drawShowroomMesh(it, 0.24f, 0.24f, 0.27f, 0.08f, 0f, false) }

        if (isPolice) {
            drawShowroomMesh(policeKit.darkLivery, 0.10f, 0.11f, 0.14f, 0.35f, 0f, false)
            drawShowroomMesh(policeKit.pushBumper, 0.22f, 0.24f, 0.28f, 0.8f, 0f, false)
            drawShowroomMesh(policeKit.lightbarBase, 0.18f, 0.20f, 0.24f, 0.7f, 0f, false)
            val strobeRed = if (((ambientTime * 6f).toInt() % 2) == 0) 1.4f else 0.35f
            val strobeBlue = if (((ambientTime * 6f).toInt() % 2) == 1) 1.4f else 0.35f
            drawShowroomMesh(policeKit.lightbarRed, 1f, 0.14f, 0.14f, 0.1f, strobeRed, false)
            drawShowroomMesh(policeKit.lightbarBlue, 0.14f, 0.48f, 1f, 0.1f, strobeBlue, false)
        }
        if (isTaxi) {
            drawShowroomMesh(taxiKit.roofBase, 0.98f, 0.82f, 0.16f, 0.3f, 0f, false)
            drawShowroomMesh(taxiKit.roofBeacon, 1f, 0.92f, 0.55f, 0.1f, 0.95f, false)
            drawShowroomMesh(taxiKit.checkerAccent, 0.92f, 0.92f, 0.92f, 0.2f, 0f, false)
        }
        if (hasGtWing) {
            drawShowroomMesh(gtWing, bodyRgb[0] * 0.45f, bodyRgb[1] * 0.45f, bodyRgb[2] * 0.45f, 0.65f, 0f, false)
        }

        // Lights
        drawShowroomMesh(meshSet.headlights, 1.0f, 0.97f, 0.88f, 0.1f, 1.15f, false)
        val tailPulse = 0.65f + 0.35f * revIntensity
        drawShowroomMesh(meshSet.tailLeft, 1f, 0.12f, 0.14f, 0.1f, tailPulse, false)
        drawShowroomMesh(meshSet.tailRight, 1f, 0.12f, 0.14f, 0.1f, tailPulse, false)
        val signalGlow = if (((ambientTime * 2.2f).toInt() % 2) == 0) 0.55f else 0.08f
        drawShowroomMesh(meshSet.signalLeft, 1f, 0.64f, 0.10f, 0.1f, signalGlow, false)
        drawShowroomMesh(meshSet.signalRight, 1f, 0.64f, 0.10f, 0.1f, signalGlow, false)

        // Custom Vanity License Plate
        meshSet.plateQuad?.let { plate ->
            if (plateTex != 0) {
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, plateTex)
                drawShowroomMesh(plate, 1f, 1f, 1f, 0.12f, 0.15f, true)
            }
        }

        // 4 Rotating Dyno Wheels
        val axX = meshSet.wheelTrackX
        val wy = meshSet.wheelRadius
        val axles = arrayOf(
            floatArrayOf(-axX, wy, meshSet.frontAxleZ, 0f),
            floatArrayOf(axX, wy, meshSet.frontAxleZ, 180f),
            floatArrayOf(-axX, wy, meshSet.rearAxleZ, 0f),
            floatArrayOf(axX, wy, meshSet.rearAxleZ, 180f)
        )
        for (a in axles) {
            System.arraycopy(carMat, 0, modelM, 0, 16)
            Matrix.translateM(modelM, 0, a[0], a[1], a[2])
            if (a[3] != 0f) Matrix.rotateM(modelM, 0, a[3], 0f, 1f, 0f)
            Matrix.rotateM(modelM, 0, wheelAngleDeg * if (a[3] == 0f) 1f else -1f, 1f, 0f, 0f)
            drawShowroomMesh(meshSet.wheel, 0.92f, 0.94f, 0.97f, 0.85f, 0f, false)
        }

        // Additive Floor Contact Shadow + Neon Underglow + Rev Exhaust Flames
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(glowProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        // Contact Shadow
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, 0.025f, 0f)
        Matrix.scaleM(modelM, 0, meshSet.shadowW * 1.15f, 1f, meshSet.shadowL * 1.08f)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(uGlowMvp, 1, false, mvpM, 0)
        GLES30.glUniform4f(uGlowColor, 0f, 0f, 0f, 0.72f)
        floorQuad.draw()

        // Underglow Pool (uses equipped Underglow or subtle cyan showcase rim)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex)
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, 0.032f, 0f)
        val glowScale = if (glow.intensity > 0f) 1.38f else 1.25f
        Matrix.scaleM(modelM, 0, meshSet.shadowW * glowScale, 1f, meshSet.shadowL * glowScale)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(uGlowMvp, 1, false, mvpM, 0)
        val glowAlpha = if (glow.intensity > 0f) 0.58f + 0.14f * sin(ambientTime * 3.2f) else 0.16f
        GLES30.glUniform4f(uGlowColor, glowRgb[0], glowRgb[1], glowRgb[2], glowAlpha)
        floorQuad.draw()

        // Rev Exhaust Flames when revPulse > 0.04
        if (revIntensity > 0.04f) {
            val outerRgb = RashMonetizationCatalog.argbToRgbFloats(flame.outerColorLong)
            val coreRgb = RashMonetizationCatalog.argbToRgbFloats(flame.coreColorLong)
            GLES30.glUseProgram(studioProg)
            for (sideX in floatArrayOf(-0.44f, 0.44f)) {
                System.arraycopy(carMat, 0, modelM, 0, 16)
                Matrix.translateM(modelM, 0, sideX, 0.34f, meshSet.rearLightZ + 0.14f)
                Matrix.rotateM(modelM, 0, 180f, 0f, 1f, 0f)
                val flLen = 0.65f + revIntensity * (0.85f + 0.25f * sin(ambientTime * 48f))
                Matrix.scaleM(modelM, 0, 0.9f, 0.9f, flLen)
                drawShowroomMesh(flameCone, outerRgb[0], outerRgb[1], outerRgb[2], 0f, 1.5f, false)
                Matrix.scaleM(modelM, 0, 0.55f, 0.55f, 0.72f)
                drawShowroomMesh(flameCone, coreRgb[0], coreRgb[1], coreRgb[2], 0f, 1.9f, false)
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawShowroomMesh(
        mesh: GlMesh,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        metallic: Float,
        emissive: Float,
        useTex: Boolean
    ) {
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpM, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelM, 0)
        GLES30.glUniform3f(uTint, tintR, tintG, tintB)
        GLES30.glUniform1f(uMetallic, metallic)
        GLES30.glUniform1f(uEmissive, emissive)
        GLES30.glUniform1i(uUseTex, if (useTex) 1 else 0)
        mesh.draw()
    }

    private fun buildTurntableMesh(): GlMesh {
        val mb = MeshBuilder()
        val segs = 48
        val radius = 3.15f
        val topY = 0.01f
        val botY = -0.18f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * Math.PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * Math.PI.toFloat())
            val x0 = cos(a0) * radius
            val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius
            val z1 = sin(a1) * radius
            mb.tri(0f, topY, 0f, x1, topY, z1, x0, topY, z0, 0.72f, 0.76f, 0.84f)
            mb.quad(x0, topY, z0, x1, topY, z1, x1, botY, z1, x0, botY, z0, 0.48f, 0.52f, 0.62f)
        }
        return mb.build()
    }

    private fun buildFloorQuadMesh(): GlMesh {
        val mb = MeshBuilder()
        mb.quad(
            -0.5f, 0f, -0.5f,
            0.5f, 0f, -0.5f,
            0.5f, 0f, 0.5f,
            -0.5f, 0f, 0.5f,
            1f, 1f, 1f
        )
        return mb.build()
    }

    private fun buildShaders() {
        val vs = """
            #version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=1) in vec3 aNorm;
            layout(location=2) in vec2 aUv;
            layout(location=3) in vec3 aCol;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec2 vUv;
            out vec3 vCol;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNorm);
                vUv = aUv;
                vCol = aCol;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val fs = """
            #version 300 es
            precision mediump float;
            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec2 vUv;
            in vec3 vCol;
            uniform vec3 uCamPos;
            uniform vec3 uTint;
            uniform float uMetallic;
            uniform float uEmissive;
            uniform int uUseTex;
            uniform sampler2D uTex;
            out vec4 fragColor;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 base = vCol * uTint;
                if (uUseTex == 1) {
                    base *= texture(uTex, vUv).rgb;
                }
                // Studio 3-point softbox lighting + rim reflection
                vec3 keyDir = normalize(vec3(0.45, 0.85, 0.35));
                vec3 fillDir = normalize(vec3(-0.7, 0.35, -0.5));
                float ndotlKey = max(dot(N, keyDir), 0.0);
                float ndotlFill = max(dot(N, fillDir), 0.0);
                vec3 H = normalize(keyDir + V);
                float specPow = mix(18.0, 96.0, uMetallic);
                float spec = pow(max(dot(N, H), 0.0), specPow) * (0.35 + uMetallic * 1.15);
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * (0.25 + uMetallic * 0.65);
                vec3 lit = base * (0.28 + ndotlKey * 0.92 + ndotlFill * 0.32);
                lit += vec3(0.95, 0.97, 1.0) * spec;
                lit += vec3(0.32, 0.72, 1.0) * fresnel;
                lit += base * uEmissive;
                lit = lit / (lit + vec3(0.65)); // soft ACES-like highlight rolloff
                fragColor = vec4(pow(clamp(lit, 0.0, 1.0), vec3(1.0/1.1)), 1.0);
            }
        """.trimIndent()

        studioProg = compileProgram(vs, fs)
        uMvp = GLES30.glGetUniformLocation(studioProg, "uMvp")
        uModel = GLES30.glGetUniformLocation(studioProg, "uModel")
        uCamPos = GLES30.glGetUniformLocation(studioProg, "uCamPos")
        uTint = GLES30.glGetUniformLocation(studioProg, "uTint")
        uMetallic = GLES30.glGetUniformLocation(studioProg, "uMetallic")
        uEmissive = GLES30.glGetUniformLocation(studioProg, "uEmissive")
        uUseTex = GLES30.glGetUniformLocation(studioProg, "uUseTex")

        val gVs = """
            #version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=2) in vec2 aUv;
            uniform mat4 uMvp;
            out vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val gFs = """
            #version 300 es
            precision mediump float;
            in vec2 vUv;
            uniform vec4 uColor;
            uniform sampler2D uTex;
            out vec4 fragColor;
            void main() {
                vec2 uv = clamp(vUv, 0.0, 1.0);
                vec4 t = texture(uTex, uv);
                fragColor = t * uColor;
            }
        """.trimIndent()

        glowProg = compileProgram(gVs, gFs)
        uGlowMvp = GLES30.glGetUniformLocation(glowProg, "uMvp")
        uGlowColor = GLES30.glGetUniformLocation(glowProg, "uColor")
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also {
            GLES30.glShaderSource(it, vsSrc)
            GLES30.glCompileShader(it)
        }
        val fs = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also {
            GLES30.glShaderSource(it, fsSrc)
            GLES30.glCompileShader(it)
        }
        return GLES30.glCreateProgram().also { p ->
            GLES30.glAttachShader(p, vs)
            GLES30.glAttachShader(p, fs)
            GLES30.glLinkProgram(p)
            GLES30.glDeleteShader(vs)
            GLES30.glDeleteShader(fs)
        }
    }
}
