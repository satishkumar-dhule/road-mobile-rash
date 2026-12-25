package com.example.ui.rash.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLSurfaceView
import android.view.TextureView
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Hardware-accelerated OpenGL ES 2.0 TextureView host.
 * Unlike GLSurfaceView (which subclasses SurfaceView and joins ViewRootImpl's
 * SurfaceSyncGroup, causing 1000ms transaction timeouts on Android 14–16+ inside
 * Jetpack Compose AndroidView/Crossfade), TextureView renders directly into HWUI's
 * RenderNode layer while preserving full 60 FPS EGL2 rendering, Compose rounded
 * corner clipping, and smooth resolution scaling via SurfaceTexture.setDefaultBufferSize.
 */
internal class RashGlTextureView(
    context: Context,
    private val renderer: GLSurfaceView.Renderer,
    private val maxBufferWidthPx: Int = 768
) : TextureView(context), TextureView.SurfaceTextureListener {

    private val lock = ReentrantLock()
    private val cond = lock.newCondition()
    private var glThread: GlRenderThread? = null
    private var surfaceTex: SurfaceTexture? = null
    private var viewWidth = 0
    private var viewHeight = 0
    private var sizeDirty = false
    private var paused = false
    private var destroyed = false

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun onResume() {
        lock.withLock {
            paused = false
            destroyed = false
            if (surfaceTex != null && glThread == null) {
                startThreadLocked()
            }
            cond.signalAll()
        }
    }

    fun onPause() {
        lock.withLock {
            paused = true
            cond.signalAll()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        onResume()
    }

    override fun onDetachedFromWindow() {
        stopThread()
        super.onDetachedFromWindow()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        val (bufW, bufH) = computeBufferSize(width, height)
        try {
            surface.setDefaultBufferSize(bufW, bufH)
        } catch (_: Exception) {
        }
        lock.withLock {
            surfaceTex = surface
            viewWidth = bufW
            viewHeight = bufH
            sizeDirty = true
            destroyed = false
            if (!paused && glThread == null) {
                startThreadLocked()
            }
            cond.signalAll()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        val (bufW, bufH) = computeBufferSize(width, height)
        try {
            surface.setDefaultBufferSize(bufW, bufH)
        } catch (_: Exception) {
        }
        lock.withLock {
            viewWidth = bufW
            viewHeight = bufH
            sizeDirty = true
            cond.signalAll()
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun computeBufferSize(width: Int, height: Int): Pair<Int, Int> {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        if (maxBufferWidthPx in 1 until w) {
            val scale = maxBufferWidthPx.toFloat() / w.toFloat()
            return (w * scale).toInt().coerceAtLeast(240) to (h * scale).toInt().coerceAtLeast(240)
        }
        return w to h
    }

    private fun startThreadLocked() {
        val thread = GlRenderThread()
        glThread = thread
        thread.start()
    }

    private fun stopThread() {
        val threadToJoin: GlRenderThread?
        lock.withLock {
            destroyed = true
            surfaceTex = null
            threadToJoin = glThread
            glThread = null
            cond.signalAll()
        }
        if (threadToJoin != null && Thread.currentThread() !== threadToJoin) {
            try {
                threadToJoin.join(450L)
            } catch (_: InterruptedException) {
            }
        }
    }

    private inner class GlRenderThread : Thread("RashGlTextureThread") {
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private val surfaceCreatedNotified = AtomicBoolean(false)

        override fun run() {
            try {
                if (!initEgl()) return
                while (true) {
                    var st: SurfaceTexture?
                    var w = 0
                    var h = 0
                    var resize = false
                    lock.withLock {
                        while (!destroyed && (paused || surfaceTex == null)) {
                            cond.await(100L, TimeUnit.MILLISECONDS)
                        }
                        if (destroyed) return
                        st = surfaceTex
                        w = viewWidth
                        h = viewHeight
                        resize = sizeDirty
                        sizeDirty = false
                    }

                    val targetTex = st ?: continue
                    if (eglSurface === EGL14.EGL_NO_SURFACE) {
                        if (!createWindowSurface(targetTex)) return
                        if (surfaceCreatedNotified.compareAndSet(false, true)) {
                            renderer.onSurfaceCreated(null, null)
                        }
                        resize = true
                    }

                    if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                        continue
                    }

                    if (resize) {
                        renderer.onSurfaceChanged(null, w, h)
                    }

                    val frameStartNs = System.nanoTime()
                    renderer.onDrawFrame(null)
                    val swapStartNs = System.nanoTime()
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                    val swapDurationNs = System.nanoTime() - swapStartNs

                    // If eglSwapBuffers took >= 5ms, the system EGL/BufferQueue is already VSYNC-throttling.
                    // Do NOT sleep in that case, as any OS thread sleep on top of VSYNC causes a missed 16.6ms deadline.
                    // Only if eglSwapBuffers returned immediately (< 5ms, e.g. unthrottled emulator driver),
                    // pace to 60 FPS (16.6ms) using the remaining time in the frame.
                    if (swapDurationNs < 5_000_000L) {
                        val frameDurationNs = System.nanoTime() - frameStartNs
                        val remainingNs = 16_666_667L - frameDurationNs
                        if (remainingNs > 2_000_000L) {
                            sleep(remainingNs / 1_000_000L)
                        }
                    }
                }
            } catch (_: InterruptedException) {
            } catch (_: Throwable) {
            } finally {
                releaseEgl()
            }
        }

        private fun initEgl(): Boolean {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay === EGL14.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

            val config = chooseConfig(eglDisplay) ?: return false
            val ctxAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)
            return eglContext !== EGL14.EGL_NO_CONTEXT
        }

        private fun createWindowSurface(surface: SurfaceTexture): Boolean {
            val config = chooseConfig(eglDisplay) ?: return false
            val surfAttrs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, surfAttrs, 0)
            if (eglSurface === EGL14.EGL_NO_SURFACE) return false
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false
            EGL14.eglSwapInterval(eglDisplay, 1)
            return true
        }

        private fun chooseConfig(display: EGLDisplay): EGLConfig? {
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            val primaryAttrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 0,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            if (EGL14.eglChooseConfig(display, primaryAttrs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            val fallbackAttrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            if (EGL14.eglChooseConfig(display, fallbackAttrs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            return null
        }

        private fun releaseEgl() {
            if (eglDisplay !== EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface !== EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    eglSurface = EGL14.EGL_NO_SURFACE
                }
                if (eglContext !== EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                    eglContext = EGL14.EGL_NO_CONTEXT
                }
                EGL14.eglTerminate(eglDisplay)
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
        }
    }
}
