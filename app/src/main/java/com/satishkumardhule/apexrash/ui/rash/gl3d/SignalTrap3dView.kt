package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.satishkumardhule.apexrash.rash.RashUiState
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

/**
 * Jetpack Compose wrapper hosting the hardware-accelerated OpenGL ES 3.0 3D highway viewport.
 * Attempts 4x MSAA antialiasing and falls back cleanly to standard RGBA8888 + Depth16/24.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun SignalTrap3dView(
    state: RashUiState,
    onSteerDirect: (Float) -> Unit,
    onSteerRelease: () -> Unit,
    modifier: Modifier = Modifier,
    renderStateProvider: (() -> RashUiState)? = null,
    directorCutAngleProvider: (() -> com.satishkumardhule.apexrash.rash.DirectorCutAngle?)? = null,
    onGraphicsAutoDowngraded: ((String, String, Float) -> Unit)? = null
) {
    val renderer = remember { SignalTrapGlRenderer() }
    renderer.latestState = state
    renderer.renderStateProvider = renderStateProvider
    renderer.directorCutAngleProvider = directorCutAngleProvider
    renderer.onGraphicsAutoDowngraded = onGraphicsAutoDowngraded
    val lifecycleOwner = LocalLifecycleOwner.current
    val glViewRef = remember { arrayOfNulls<GLSurfaceView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef[0]?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef[0]?.onPause()
            glViewRef[0] = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            GLSurfaceView(context).apply {
                setEGLContextClientVersion(3)
                setEGLConfigChooser(SafeMsaaConfigChooser())
                preserveEGLContextOnPause = true
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

                // Optional direct road-drag steering (keeps mobile touch buttons responsive too)
                var dragging = false
                setOnTouchListener { v, event ->
                    val w = v.width.coerceAtLeast(1).toFloat()
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            dragging = true
                            val norm = ((event.x / w) * 2f - 1f).coerceIn(-1f, 1f)
                            onSteerDirect(norm)
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (dragging) {
                                val norm = ((event.x / w) * 2f - 1f).coerceIn(-1f, 1f)
                                onSteerDirect(norm)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (dragging) {
                                dragging = false
                                onSteerRelease()
                            }
                            true
                        }
                        else -> false
                    }
                }
                glViewRef[0] = this
            }
        },
        update = {
            renderer.latestState = state
        }
    )
}

/**
 * Picks a 4x MSAA antialiased RGBA8888 + Depth24 config when supported,
 * gracefully falling back to standard non-MSAA RGBA8888 + Depth16 on constrained GPUs/emulators.
 */
private class SafeMsaaConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val msaaSpec = intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 24,
            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL10.EGL_SAMPLE_BUFFERS, 1,
            EGL10.EGL_SAMPLES, 4,
            EGL10.EGL_NONE
        )
        val cfg = tryPick(egl, display, msaaSpec)
        if (cfg != null) return cfg

        val fallback24 = intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 24,
            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL10.EGL_NONE
        )
        tryPick(egl, display, fallback24)?.let { return it }

        val fallback16 = intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL10.EGL_NONE
        )
        return tryPick(egl, display, fallback16)
            ?: throw IllegalStateException("No compatible OpenGL ES 3.0 EGLConfig found.")
    }

    private fun tryPick(egl: EGL10, display: EGLDisplay, spec: IntArray): EGLConfig? {
        val num = IntArray(1)
        if (!egl.eglChooseConfig(display, spec, null, 0, num) || num[0] <= 0) return null
        val configs = arrayOfNulls<EGLConfig>(num[0])
        if (!egl.eglChooseConfig(display, spec, configs, num[0], num)) return null
        return configs.firstOrNull()
    }

    companion object {
        private const val EGL_OPENGL_ES3_BIT = 0x0040
    }
}
