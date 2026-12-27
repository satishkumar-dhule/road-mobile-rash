package com.satishkumardhule.apexrash.ui.rash.scene3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashWeapon
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated OpenGL ES 2.0 3D scene viewport with Blinn-Phong shading,
 * Fresnel cyberpunk rim lighting, dynamic dual point lights (red/blue strobe on BUSTED,
 * fire flicker on WRECKED, sweeping gold/cyan on VICTORY), and drag-to-orbit camera.
 */
@Composable
fun RashScene3DView(
    mode: Scene3DMode,
    operator: RashOperatorSpec,
    bike: RashBikeSpec,
    weapon: RashWeapon,
    calmMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isPreview = LocalInspectionMode.current
    var userYawDeg by remember(mode) { mutableFloatStateOf(0f) }
    var userPitchDeg by remember(mode) { mutableFloatStateOf(if (mode == Scene3DMode.WRECKED) 24f else 18f) }
    var userZoom by remember(mode) { mutableFloatStateOf(1f) }

    if (isPreview) {
        Scene3DFallbackBackdrop(mode = mode, modifier = modifier)
        return
    }

    val surfaceHolder = remember { arrayOfNulls<GLSurfaceView>(1) }
    Box(
        modifier = modifier
            .background(Color(0xFF050712))
            .pointerInput(mode) {
                detectTransformGestures { _, pan, zoom, _ ->
                    userYawDeg -= pan.x * 0.42f
                    userPitchDeg = (userPitchDeg + pan.y * 0.28f).coerceIn(4f, 78f)
                    if (zoom != 1f) {
                        userZoom = (userZoom / zoom).coerceIn(0.55f, 1.85f)
                    }
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx: Context ->
                val renderer = RashScene3DRenderer(
                    appContext = ctx.applicationContext,
                    mode = mode,
                    operator = operator,
                    bike = bike,
                    weapon = weapon,
                    calmMode = calmMode
                )
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    tag = renderer
                    surfaceHolder[0] = this
                }
            },
            update = { view ->
                (view.tag as? RashScene3DRenderer)?.let { r ->
                    r.userYawDeg = userYawDeg
                    r.userPitchDeg = userPitchDeg
                    r.userZoom = userZoom
                    r.calmMode = calmMode
                }
            }
        )

        DisposableEffect(Unit) {
            onDispose {
                runCatching { surfaceHolder[0]?.onPause() }
                surfaceHolder[0] = null
            }
        }
    }
}

@Composable
private fun Scene3DFallbackBackdrop(mode: Scene3DMode, modifier: Modifier) {
    val accent = when (mode) {
        Scene3DMode.BUSTED -> Color(0xFFFF1E42)
        Scene3DMode.WRECKED -> Color(0xFFFF6B35)
        Scene3DMode.VICTORY -> Color(0xFF00F0FF)
    }
    Canvas(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(Color(0xFF090B1A), Color(0xFF04050B)))
        )
    ) {
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent)),
            radius = size.maxDimension * 0.6f,
            center = Offset(size.width * 0.5f, size.height * 0.6f)
        )
    }
}

private class RashScene3DRenderer(
    private val appContext: Context,
    private val mode: Scene3DMode,
    private val operator: RashOperatorSpec,
    private val bike: RashBikeSpec,
    private val weapon: RashWeapon,
    @Volatile var calmMode: Boolean
) : GLSurfaceView.Renderer {

    @Volatile var userYawDeg: Float = 0f
    @Volatile var userPitchDeg: Float = 18f
    @Volatile var userZoom: Float = 1f

    private var program = 0
    private var vertexBuf: FloatBuffer? = null
    private var vertexCount = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val startMs = System.currentTimeMillis()

    private var uMvp = -1
    private var uEyePos = -1
    private var uLight1Pos = -1
    private var uLight1Col = -1
    private var uLight2Pos = -1
    private var uLight2Col = -1
    private var uFogCol = -1
    private var aPos = -1
    private var aNorm = -1
    private var aCol = -1

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(
            if (mode == Scene3DMode.BUSTED) 0.03f else if (mode == Scene3DMode.WRECKED) 0.05f else 0.02f,
            0.03f,
            if (mode == Scene3DMode.VICTORY) 0.09f else 0.07f,
            1f
        )

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vs)
            GLES20.glAttachShader(p, fs)
            GLES20.glLinkProgram(p)
        }
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uEyePos = GLES20.glGetUniformLocation(program, "uEyePos")
        uLight1Pos = GLES20.glGetUniformLocation(program, "uLight1Pos")
        uLight1Col = GLES20.glGetUniformLocation(program, "uLight1Col")
        uLight2Pos = GLES20.glGetUniformLocation(program, "uLight2Pos")
        uLight2Col = GLES20.glGetUniformLocation(program, "uLight2Col")
        uFogCol = GLES20.glGetUniformLocation(program, "uFogCol")
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aCol = GLES20.glGetAttribLocation(program, "aCol")

        val mesh = RashTacticalRider3D.buildSceneMesh(mode, operator, bike, weapon, context = appContext)
        vertexBuf = mesh.toFloatBuffer()
        vertexCount = mesh.vertexCount
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.2f, 38f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val buf = vertexBuf ?: return
        if (program == 0 || vertexCount == 0) return

        val t = (System.currentTimeMillis() - startMs) * 0.001f
        val orbitRate = if (calmMode) 0.14f else when (mode) {
            Scene3DMode.BUSTED -> 0.28f
            Scene3DMode.WRECKED -> 0.22f
            Scene3DMode.VICTORY -> 0.34f
        }
        val yawRad = Math.toRadians((userYawDeg + sin(t * orbitRate) * 24f).toDouble()).toFloat()
        val pitchRad = Math.toRadians(userPitchDeg.coerceIn(4f, 78f).toDouble()).toFloat()
        val baseDist = when (mode) {
            Scene3DMode.BUSTED -> 4.55f
            Scene3DMode.WRECKED -> 3.55f
            Scene3DMode.VICTORY -> 3.75f
        }
        val dist = baseDist * userZoom.coerceIn(0.55f, 1.85f)
        val lookY = if (mode == Scene3DMode.WRECKED) 0.36f else 0.78f
        val horizD = cos(pitchRad) * dist
        val eyeX = sin(yawRad) * horizD
        val eyeY = (lookY + sin(pitchRad) * dist + sin(t * 0.4f) * 0.06f).coerceAtLeast(0.28f)
        val eyeZ = cos(yawRad) * horizD

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, lookY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uEyePos, eyeX, eyeY, eyeZ)

        // Dynamic dramatic dual point lighting per cinematic mode
        when (mode) {
            Scene3DMode.BUSTED -> {
                val strobe = if (calmMode) 0.5f else if (sin(t * 9.5f) > 0f) 1.0f else 0.22f
                val blueStrobe = if (calmMode) 0.5f else if (sin(t * 9.5f) <= 0f) 1.0f else 0.22f
                GLES20.glUniform3f(uLight1Pos, -2.1f, 1.9f, -1.8f)
                GLES20.glUniform3f(uLight1Col, 1.0f * strobe, 0.14f * strobe, 0.26f * strobe)
                GLES20.glUniform3f(uLight2Pos, 2.1f, 1.9f, -1.9f)
                GLES20.glUniform3f(uLight2Col, 0.12f * blueStrobe, 0.72f * blueStrobe, 1.0f * blueStrobe)
                GLES20.glUniform3f(uFogCol, 0.04f, 0.03f, 0.09f)
            }
            Scene3DMode.WRECKED -> {
                val flicker = if (calmMode) 0.85f else 0.72f + 0.28f * sin(t * 14f) * cos(t * 6.5f)
                GLES20.glUniform3f(uLight1Pos, 0.7f, 1.1f, 0.3f)
                GLES20.glUniform3f(uLight1Col, 1.0f * flicker, 0.42f * flicker, 0.14f * flicker)
                GLES20.glUniform3f(uLight2Pos, -2.0f, 2.4f, 2.0f)
                GLES20.glUniform3f(uLight2Col, 0.35f, 0.62f, 0.95f)
                GLES20.glUniform3f(uFogCol, 0.06f, 0.03f, 0.05f)
            }
            Scene3DMode.VICTORY -> {
                val sweep = sin(t * 1.4f) * 2.2f
                GLES20.glUniform3f(uLight1Pos, sweep, 2.6f, 2.0f)
                GLES20.glUniform3f(uLight1Col, 0.10f, 0.95f, 1.0f)
                GLES20.glUniform3f(uLight2Pos, -sweep, 2.2f, 1.6f)
                GLES20.glUniform3f(uLight2Col, 1.0f, 0.24f, 0.58f)
                GLES20.glUniform3f(uFogCol, 0.02f, 0.04f, 0.10f)
            }
        }

        val stride = RashMeshBuilder.STRIDE_BYTES
        buf.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aPos)

        buf.position(3)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aNorm)

        buf.position(6)
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aCol)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also { sh ->
            GLES20.glShaderSource(sh, src)
            GLES20.glCompileShader(sh)
        }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec4 aCol;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec4 vCol;
            void main() {
                vWorldPos = aPos;
                vNorm = aNorm;
                vCol = aCol;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uEyePos;
            uniform vec3 uLight1Pos;
            uniform vec3 uLight1Col;
            uniform vec3 uLight2Pos;
            uniform vec3 uLight2Col;
            uniform vec3 uFogCol;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec4 vCol;
            void main() {
                vec3 N = normalize(vNorm);
                vec3 V = normalize(uEyePos - vWorldPos);

                // Base hemisphere ambient + crisp key light
                vec3 ambient = vCol.rgb * (0.28 + 0.14 * max(N.y, 0.0));
                vec3 keyDir = normalize(vec3(0.35, 0.85, 0.65));
                float keyDiff = max(dot(N, keyDir), 0.0);
                vec3 lit = ambient + vCol.rgb * keyDiff * 0.62;

                // Dynamic Point Light 1 (Red strobe / Fire / Cyan sweep)
                vec3 L1 = uLight1Pos - vWorldPos;
                float d1 = length(L1);
                L1 = normalize(L1);
                float att1 = 1.0 / (1.0 + 0.14 * d1 * d1);
                vec3 H1 = normalize(L1 + V);
                float diff1 = max(dot(N, L1), 0.0);
                float spec1 = pow(max(dot(N, H1), 0.0), 28.0);
                lit += (vCol.rgb * diff1 * 1.15 + spec1 * 0.55) * uLight1Col * att1;

                // Dynamic Point Light 2 (Blue strobe / Cool fill / Magenta sweep)
                vec3 L2 = uLight2Pos - vWorldPos;
                float d2 = length(L2);
                L2 = normalize(L2);
                float att2 = 1.0 / (1.0 + 0.14 * d2 * d2);
                vec3 H2 = normalize(L2 + V);
                float diff2 = max(dot(N, L2), 0.0);
                float spec2 = pow(max(dot(N, H2), 0.0), 28.0);
                lit += (vCol.rgb * diff2 * 1.05 + spec2 * 0.45) * uLight2Col * att2;

                // Cyberpunk Fresnel rim light for sharp tactical armor silhouettes
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                lit += (uLight1Col * 0.28 + uLight2Col * 0.28) * rim;

                // Distance fog fade into obsidian night sky
                float dist = length(uEyePos - vWorldPos);
                float fog = clamp((dist - 5.2) / 10.5, 0.0, 0.90);
                vec3 finalCol = mix(lit, uFogCol, fog);
                gl_FragColor = vec4(clamp(finalCol, 0.0, 1.0), vCol.a);
            }
        """
    }
}
