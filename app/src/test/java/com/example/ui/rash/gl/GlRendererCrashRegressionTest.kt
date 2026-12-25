package com.example.ui.rash.gl

import android.app.Application
import android.opengl.Matrix
import androidx.test.core.app.ApplicationProvider
import com.example.rash.RashCameraView
import com.example.rash.RashCatalog
import com.example.rash.RashViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated visual, camera-framing, shader-hygiene, and stability harness
 * executing RashGlRenderer across all 6 tracks, 4 camera viewpoints, combat/crash states,
 * and 120 simulated frames per track.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlRendererCrashRegressionTest {

    @Test
    fun rendererExecutesAllTracksAndFramesWithoutIndexOverflow() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        if (vm.state.value.soundEnabled) vm.toggleSound()
        if (vm.state.value.hapticsEnabled) vm.toggleHaptics()

        val renderer = RashGlRenderer(app)
        renderer.onSurfaceChanged(null, 640, 1138)

        for (trackIdx in RashCatalog.tracks.indices) {
            vm.startRace(trackIdx)
            repeat(120) { frame ->
                if (frame % 25 == 0) vm.cycleCameraView()
                when {
                    frame in 20..35 -> vm.setSteerButton(-0.6f)
                    frame == 36 -> vm.onSteerRelease()
                    frame in 40..55 -> vm.setNitro(true)
                    frame == 56 -> vm.setNitro(false)
                    frame == 60 -> vm.performKick()
                    frame == 75 -> vm.performStrike()
                    frame in 85..92 -> vm.setBrake(true)
                    frame == 93 -> vm.setBrake(false)
                }
                vm.stepSimulationForTest(0.016f)
                renderer.stateSnapshot = vm.state.value
                renderer.onDrawFrame(null)
            }
        }
    }

    @Test
    fun cameraPresetsFramePlayerBikeAboveControlsAndKeepHorizonVisible() {
        val proj = FloatArray(16)
        val view = FloatArray(16)
        val vp = FloatArray(16)
        val out = FloatArray(4)

        val externalViews = listOf(RashCameraView.CHASE, RashCameraView.LOW, RashCameraView.AERIAL)
        for (camView in externalViews) {
            val preset = RashGlRenderer.cameraPresetFor(camView)
            Matrix.perspectiveM(proj, 0, preset.fov, 720f / 1280f, 0.4f, 440f)
            Matrix.setLookAtM(
                view, 0,
                0f, preset.camH, -preset.camZ,
                0f, preset.camH - preset.lookDrop, preset.lookDist,
                0f, 1f, 0f
            )
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
            Matrix.scaleM(vp, 0, -1f, 1f, 1f)

            // Player bike & rider center sits at (0, 0.70, 0)
            Matrix.multiplyMV(out, 0, vp, 0, floatArrayOf(0f, 0.70f, 0f, 1f), 0)
            assertTrue("Bike must be in front of camera for $camView", out[3] > 0f)
            val ndcY = out[1] / out[3]
            val screenY = (1f - ndcY) * 0.5f // 0 = top, 1 = bottom
            assertTrue(
                "Bike center screenY=$screenY should sit cleanly between 0.56 and 0.77 above bottom controls for $camView",
                screenY in 0.56f..0.77f
            )

            // Far highway horizon at z=260m should stay in upper half of screen
            Matrix.multiplyMV(out, 0, vp, 0, floatArrayOf(0f, 0f, 260f, 1f), 0)
            val horizonScreenY = (1f - (out[1] / out[3])) * 0.5f
            assertTrue(
                "Horizon screenY=$horizonScreenY should frame sky & highway cleanly for $camView",
                horizonScreenY in 0.25f..0.54f
            )
        }
    }

    @Test
    fun lobbyStageRendersAllOperatorsAndBikesWithoutError() {
        val stageRenderer = RashLobbyStageRenderer()
        stageRenderer.onSurfaceChanged(null, 800, 900)
        for (op in RashCatalog.operators) {
            for (bike in RashCatalog.bikes) {
                stageRenderer.operatorId = op.id
                stageRenderer.bikeId = bike.id
                stageRenderer.yawDeg += 45f
                stageRenderer.onDrawFrame(null)
            }
        }
    }

    @Test
    fun pbrAndAcesShadersContainExpectedUniformsAndSafeCurves() {
        assertTrue(RashGlShaders.MESH_FRAG.contains("D_GGX"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("V_SmithGGXCorrelatedFast"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("F_Schlick"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("uClearcoat"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("uRoughness"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("uMetallic"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("uSkinTex"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("uSkinStyle"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("acesFilmic"))
        assertTrue(RashGlShaders.MESH_FRAG.contains("max(c, vec3(0.0001))"))
        assertTrue(RashGlShaders.ROAD_FRAG.contains("uSkyHorizon"))
        assertTrue(RashGlShaders.ROAD_FRAG.contains("uCamPos"))
        assertTrue(RashGlShaders.ROAD_FRAG.contains("uSunDir"))
        assertTrue(RashGlShaders.ROAD_FRAG.contains("acesFilmic"))
        assertTrue(RashGlShaders.ROAD_FRAG.contains("azimAlign"))
        assertTrue(RashGlShaders.SKY_FRAG.contains("phaseMie"))
        assertTrue(RashGlShaders.SOLID_FRAG.contains("uSunColor"))
    }

    @Test
    fun catmullClarkSubdivisionGeneratesSmoothOrganicNormalsWithoutNaNs() {
        val (verts, faces) = RashSubdivision.makeBoxCage(0f, 0f, 0f, 0.5f, 0.4f, 0.3f, 0.8f, 0.6f, 0.4f)
        val subdivided = RashSubdivision.subdivide(verts, faces, iterations = 2)
        // 6 quad faces * 4^2 quads = 96 quads -> 192 triangles
        assertTrue("Expected 192 subdivided triangles, got ${subdivided.triangleCount}", subdivided.triangleCount == 192)
        for (i in 0 until subdivided.vertexCount) {
            val nx = subdivided.normals[i * 3]
            val ny = subdivided.normals[i * 3 + 1]
            val nz = subdivided.normals[i * 3 + 2]
            val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            assertTrue("Normal must be unit length, was $len", kotlin.math.abs(len - 1f) < 0.02f)
            assertFalse(subdivided.positions[i * 3].isNaN())
        }
    }

    @Test
    fun characterSkinAtlasesAndShowcaseGlbExportValidGltfBinaryForEveryOperator() {
        val models = RashGlModels3D()
        val hashes = HashSet<Int>()
        for (style in 0..6) {
            val maps = RashSkinTextures.generateSkinMaps(style, size = 128)
            val png = maps.encodeAlbedoPng()
            assertTrue("Skin PNG $style should be non-empty", png.size > 200)
            hashes.add(maps.albedoBitmap.getPixel(32, 32) xor maps.albedoBitmap.getPixel(64, 96))
            maps.albedoBitmap.recycle()
            maps.roughnessBitmap.recycle()
        }
        assertTrue("Each character style should generate distinct visual textures", hashes.size >= 5)

        for (op in RashCatalog.operators) {
            val bike = RashCatalog.bikes[op.id % RashCatalog.bikes.size]
            val glb = models.buildShowcaseGlb(
                operatorIndex = op.id,
                bikeR = bike.primaryColor.red, bikeG = bike.primaryColor.green, bikeB = bike.primaryColor.blue,
                suitR = op.suitColor.red, suitG = op.suitColor.green, suitB = op.suitColor.blue
            )
            glb.order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val magic = glb.getInt(0)
            val version = glb.getInt(4)
            val totalLen = glb.getInt(8)
            assertTrue("Valid glTF magic expected", magic == 0x46546C67)
            assertTrue("glTF version 2 expected", version == 2)
            assertTrue("Buffer capacity matches GLB length", totalLen == glb.remaining())
        }
    }

    @Test
    fun filamentNativeGateDoesNotCrashJvmTests() {
        // Ensures safe runtime fallback when native JNI .so libraries are absent in Robolectric
        val available = FilamentNativeGate.isAvailable()
        assertFalse("Robolectric JVM does not load native .so binaries", available)
    }

    @Test
    fun textureViewLifecycleDoesNotBlockOrLeak() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val stageRenderer = RashLobbyStageRenderer(app)
        val view = RashGlTextureView(app, stageRenderer, maxBufferWidthPx = 720)
        assertTrue(android.view.TextureView::class.java.isInstance(view))
        assertFalse(android.view.SurfaceView::class.java.isInstance(view))
        view.onResume()
        view.onPause()
        val st = android.graphics.SurfaceTexture(0)
        view.onSurfaceTextureAvailable(st, 1080, 1920)
        view.onSurfaceTextureSizeChanged(st, 720, 1280)
        assertTrue(view.onSurfaceTextureDestroyed(st))
        st.release()
    }

    @Test
    fun performanceOptimizationsPrewarmMeshesGenerateFastSkinsAndHandleLod() {
        val models = RashGlModels3D()
        models.prewarmMeshes()
        val vp = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

        // Exercise both detailLod = true (near < 44m) and detailLod = false (far >= 44m) paths
        models.drawMountedOperatorAndBike(
            vpMatrix = vp, x = 0f, y = 0f, z = 10f, leanDeg = 5f,
            operatorIndex = 0, bikeR = 0.8f, bikeG = 0.2f, bikeB = 0.2f,
            suitR = 0.2f, suitG = 0.4f, suitB = 0.3f, detailLod = true
        )
        models.drawMountedOperatorAndBike(
            vpMatrix = vp, x = 1f, y = 0f, z = 60f, leanDeg = 0f,
            operatorIndex = 2, bikeR = 0.2f, bikeG = 0.4f, bikeB = 0.8f,
            suitR = 0.3f, suitG = 0.3f, suitB = 0.35f, detailLod = false
        )
        models.drawTrafficCar(
            vpMatrix = vp, x = -2f, y = 0f, z = 20f,
            oncoming = false, isSuv = false, isTruck = false, wheelSpinDeg = 0f,
            r = 0.5f, g = 0.5f, b = 0.6f, alpha = 1f, detailLod = true
        )
        models.drawTrafficCar(
            vpMatrix = vp, x = -2f, y = 0f, z = 80f,
            oncoming = true, isSuv = true, isTruck = false, wheelSpinDeg = 0f,
            r = 0.4f, g = 0.4f, b = 0.5f, alpha = 1f, detailLod = false
        )

        // Verify fast albedo-only skin atlas path used at GL texture pre-warm time
        for (style in 0..6) {
            val albedo = RashSkinTextures.generateAlbedoBitmap(style, size = 128)
            assertTrue(albedo.width == 128 && albedo.height == 128)
            albedo.recycle()
        }
    }
}
