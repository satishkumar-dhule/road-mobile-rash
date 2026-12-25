package com.example.ui.rash.gl

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Choreographer
import android.view.TextureView
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rash.RashCatalog
import com.google.android.filament.IndirectLight
import com.google.android.filament.Skybox
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

/**
 * Interactive 360-degree 3D Lobby & Garage Showcase Turntable.
 * Uses Google Filament C++ PBR + gltfio `.glb` rendering with procedural
 * 3-band Spherical Harmonics IBL + 512x512 character skin atlases when native
 * Filament JNI libraries are loaded, and automatically falls back to
 * `RashGlTextureView` (`RashLobbyStageRenderer`) in software/JVM environments.
 */
@Composable
fun RashLobbyStage3D(
    operatorId: Int,
    bikeId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val filamentAvailable = remember { FilamentNativeGate.isAvailable() }

    if (filamentAvailable) {
        FilamentShowcaseStage(
            context = context,
            operatorId = operatorId,
            bikeId = bikeId,
            modifier = modifier
        )
    } else {
        GlesFallbackShowcaseStage(
            context = context,
            operatorId = operatorId,
            bikeId = bikeId,
            modifier = modifier
        )
    }
}

internal object FilamentNativeGate {
    @Volatile
    private var checked = false

    @Volatile
    private var available = false

    fun isAvailable(): Boolean {
        if (!checked) {
            synchronized(this) {
                if (!checked) {
                    available = runCatching {
                        Utils.init()
                        true
                    }.getOrDefault(false)
                    checked = true
                }
            }
        }
        return available
    }
}

@Composable
private fun FilamentShowcaseStage(
    context: Context,
    operatorId: Int,
    bikeId: Int,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val yawDeg = remember { mutableFloatStateOf(24f) }
    val models3d = remember { RashGlModels3D() }

    val textureView = remember { TextureView(context).apply { isOpaque = true } }
    val viewerHolder = remember {
        runCatching {
            val viewer = ModelViewer(textureView)
            val engine = viewer.engine
            viewer.scene.skybox = Skybox.Builder()
                .color(0.045f, 0.058f, 0.082f, 1.0f)
                .build(engine)
            // 3-band Spherical Harmonics IBL (27 floats: neutral studio sky + warm key + cool rim)
            val shIrradiance = floatArrayOf(
                0.78f, 0.80f, 0.86f,
                0.18f, 0.20f, 0.26f,
                0.30f, 0.28f, 0.24f,
                -0.14f, -0.10f, -0.05f,
                0.08f, 0.08f, 0.10f,
                -0.06f, -0.04f, -0.02f,
                0.10f, 0.11f, 0.12f,
                0.04f, 0.04f, 0.05f,
                0.06f, 0.05f, 0.04f
            )
            viewer.scene.indirectLight = IndirectLight.Builder()
                .irradiance(3, shIrradiance)
                .intensity(38_000f)
                .build(engine)
            viewer.view.antiAliasing = com.google.android.filament.View.AntiAliasing.FXAA
            viewer.view.dynamicResolutionOptions = com.google.android.filament.View.DynamicResolutionOptions().apply {
                enabled = true
                minScale = 0.65f
                maxScale = 0.90f
            }
            viewer.cameraFocalLength = 38f
            viewer
        }.getOrNull()
    }

    if (viewerHolder == null) {
        GlesFallbackShowcaseStage(context = context, operatorId = operatorId, bikeId = bikeId, modifier = modifier)
        return
    }

    LaunchedEffect(operatorId, bikeId) {
        val op = RashCatalog.operators.firstOrNull { it.id == operatorId } ?: RashCatalog.operators.first()
        val bike = RashCatalog.bikes.firstOrNull { it.id == bikeId } ?: RashCatalog.bikes.first()
        val glb = withContext(Dispatchers.Default) {
            models3d.buildShowcaseGlb(
                operatorIndex = op.id,
                bikeR = bike.primaryColor.red, bikeG = bike.primaryColor.green, bikeB = bike.primaryColor.blue,
                suitR = op.suitColor.red, suitG = op.suitColor.green, suitB = op.suitColor.blue
            )
        }
        viewerHolder.loadModelGlb(glb)
        viewerHolder.transformToUnitCube()
    }

    DisposableEffect(lifecycleOwner, viewerHolder) {
        val choreographer = Choreographer.getInstance()
        var running = true
        var lastNs = System.nanoTime()
        val baseMat = FloatArray(16)
        val rotMat = FloatArray(16)

        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                val dt = ((frameTimeNanos - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.04f)
                lastNs = frameTimeNanos
                yawDeg.floatValue = (yawDeg.floatValue + dt * 16f) % 360f

                viewerHolder.asset?.let { asset ->
                    val tm = viewerHolder.engine.transformManager
                    val inst = tm.getInstance(asset.root)
                    if (inst != 0) {
                        Matrix.setIdentityM(baseMat, 0)
                        Matrix.rotateM(baseMat, 0, yawDeg.floatValue, 0f, 1f, 0f)
                        Matrix.scaleM(baseMat, 0, 0.72f, 0.72f, 0.72f)
                        Matrix.translateM(baseMat, 0, 0f, -0.58f, 0f)
                        System.arraycopy(baseMat, 0, rotMat, 0, 16)
                        tm.setTransform(inst, rotMat)
                    }
                }
                viewerHolder.render(frameTimeNanos)
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(frameCallback)

        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    running = true
                    choreographer.postFrameCallback(frameCallback)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    running = false
                    choreographer.removeFrameCallback(frameCallback)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            running = false
            choreographer.removeFrameCallback(frameCallback)
            lifecycleOwner.lifecycle.removeObserver(obs)
        }
    }

    AndroidView(
        factory = { textureView },
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                yawDeg.floatValue = (yawDeg.floatValue + dragAmount * 0.42f) % 360f
            }
        }
    )
}

@Composable
private fun GlesFallbackShowcaseStage(
    context: Context,
    operatorId: Int,
    bikeId: Int,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { RashLobbyStageRenderer(context) }
    renderer.operatorId = operatorId
    renderer.bikeId = bikeId

    val glView = remember {
        RashGlTextureView(
            context = context,
            renderer = renderer,
            maxBufferWidthPx = 540
        )
    }

    DisposableEffect(lifecycleOwner, glView) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                renderer.yawDeg += dragAmount * 0.42f
            }
        }
    )
}

internal class RashLobbyStageRenderer(context: Context? = null) : GLSurfaceView.Renderer {

    @Volatile
    var operatorId: Int = 0

    @Volatile
    var bikeId: Int = 0

    @Volatile
    var yawDeg: Float = 24f

    private val textures: RashGlTextures? = context?.let { RashGlTextures(it) }
    private val models3d = RashGlModels3D()
    private val plinthMesh by lazy {
        RashGlMeshBuilder(1600).apply {
            addCylinderY(0f, -0.22f, 0f, 1.66f, 1.56f, 0.12f, sides = 32, r = 0.09f, g = 0.11f, b = 0.15f)
            addCylinderY(0f, -0.10f, 0f, 1.52f, 1.46f, 0.08f, sides = 32, r = 0.16f, g = 0.19f, b = 0.25f)
            addCylinderY(0f, -0.02f, 0f, 1.46f, 1.45f, 0.025f, sides = 32, r = 0.88f, g = 0.90f, b = 0.94f)
        }.build()
    }

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)

    private var lastNs = System.nanoTime()
    private var elapsed = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.045f, 0.058f, 0.082f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        textures?.loadAll()
        models3d.initGl()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, w, h)
        Matrix.perspectiveM(proj, 0, 38f, w.toFloat() / h.toFloat(), 0.4f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.04f)
        lastNs = now
        elapsed += dt
        yawDeg = (yawDeg + dt * 16f) % 360f

        val op = RashCatalog.operators.firstOrNull { it.id == operatorId } ?: RashCatalog.operators.first()
        val bike = RashCatalog.bikes.firstOrNull { it.id == bikeId } ?: RashCatalog.bikes.first()

        GLES20.glClearColor(0.045f, 0.058f, 0.082f, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)

        val camX = sin(elapsed * 0.45f) * 0.14f
        val camY = 1.46f + kotlin.math.cos(elapsed * 0.35f) * 0.05f
        val camZ = 4.05f
        Matrix.setLookAtM(view, 0, camX, camY, camZ, 0f, 0.86f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        models3d.beginPass(
            camX = camX, camY = camY, camZ = camZ,
            sunR = 1.0f, sunG = 0.90f, sunB = 0.78f,
            fogR = 0.045f, fogG = 0.058f, fogB = 0.082f, fogScale = 0f,
            skyR = 0.24f + op.accentColor.red * 0.28f,
            skyG = 0.30f + op.accentColor.green * 0.28f,
            skyB = 0.42f + op.accentColor.blue * 0.32f,
            sunDirX = 0.56f, sunDirY = 0.72f, sunDirZ = 0.41f,
            fogEnabled = false,
            textures = textures
        )
        models3d.drawHazard3D(
            vp, plinthMesh, 0f, 0f, 0f, yawDeg = yawDeg,
            r = 0.72f + op.accentColor.red * 0.28f,
            g = 0.72f + op.accentColor.green * 0.28f,
            b = 0.74f + op.accentColor.blue * 0.28f,
            roughness = 0.26f, metallic = 0.75f, clearcoat = 0.55f
        )
        models3d.drawLobbyShowcase(
            vpMatrix = vp,
            yawDeg = yawDeg,
            timeSec = elapsed,
            operatorIndex = op.id,
            bikeR = bike.primaryColor.red, bikeG = bike.primaryColor.green, bikeB = bike.primaryColor.blue,
            suitR = op.suitColor.red, suitG = op.suitColor.green, suitB = op.suitColor.blue
        )
        models3d.endPass()
    }
}
