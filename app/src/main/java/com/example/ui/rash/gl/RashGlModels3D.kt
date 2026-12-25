package com.example.ui.rash.gl

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.rash.RashWeapon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural OpenGL ES 3D Mesh Library for sculpted, organically contoured
 * tactical biker operators, police enforcers, pedestrians, superbikes, cars,
 * trucks, and highway hazards. Each character sports a distinct procedural PBR
 * skin (EMR digital camo, hex stealth Kevlar, distressed moto leather, multicam
 * ghillie, crimson carbon-fiber, or hi-vis patrol uniform).
 */
internal class RashGlModels3D {

    val torsoMesh: RashGlMesh by lazy { buildTorsoWithLevel3Rig() }
    val headMeshes: List<RashGlMesh> by lazy {
        listOf(
            buildHeadSpetsnazLvl3(),
            buildHeadNightOpsNvg(),
            buildHeadLoneWolf(),
            buildHeadGhillieScout(),
            buildHeadApexMarshal(),
            buildHeadPolicePatrol()
        )
    }
    val upperArmMesh: RashGlMesh by lazy { buildUpperArm() }
    val foreArmMesh: RashGlMesh by lazy { buildForeArmGlove() }
    val thighMesh: RashGlMesh by lazy { buildThighArmor() }
    val shinBootMesh: RashGlMesh by lazy { buildShinBoot() }
    val weaponChainMesh: RashGlMesh by lazy { buildWeaponChain() }
    val weaponPipeMesh: RashGlMesh by lazy { buildWeaponPipe() }

    val bikeBodyMesh: RashGlMesh by lazy { buildSuperbikeBody() }
    val bikeWheelMesh: RashGlMesh by lazy {
        RashGlMeshBuilder(512).apply {
            addWheelX(0f, 0f, 0f, 0.31f, 0.18f, sides = 10, tireR = 0.08f, tireG = 0.09f, tireB = 0.10f, rimR = 0.74f, rimG = 0.78f, rimB = 0.84f)
        }.build()
    }
    val copLightbarMesh: RashGlMesh by lazy { buildCopLightbar() }
    val taxiSignMesh: RashGlMesh by lazy {
        RashGlMeshBuilder(256).apply {
            addTaperedBox(0f, 0f, 0f, 0.44f, 0.14f, 0.22f, 0.75f, 0.85f, r = 1.0f, g = 0.92f, b = 0.12f)
            addBox(0f, -0.07f, 0f, 0.38f, 0.04f, 0.18f, r = 0.16f, g = 0.18f, b = 0.22f)
        }.build()
    }

    val sedanMesh: RashGlMesh by lazy { buildCarMesh(isSuv = false) }
    val suvMesh: RashGlMesh by lazy { buildCarMesh(isSuv = true) }
    val truckMesh: RashGlMesh by lazy { buildTruckMesh() }
    val carWheelMesh: RashGlMesh by lazy {
        RashGlMeshBuilder(512).apply {
            addWheelX(0f, 0f, 0f, 0.35f, 0.24f, sides = 10, tireR = 0.08f, tireG = 0.09f, tireB = 0.10f, rimR = 0.78f, rimG = 0.80f, rimB = 0.84f)
        }.build()
    }

    val cattleMesh: RashGlMesh by lazy { buildCattleMesh() }
    val pedestrianMesh: RashGlMesh by lazy { buildPedestrianMesh() }
    val dogMesh: RashGlMesh by lazy { buildDogMesh() }
    val barricadeMesh: RashGlMesh by lazy { buildBarricadeMesh(isCop = true) }
    val roadworkMesh: RashGlMesh by lazy { buildBarricadeMesh(isCop = false) }
    val rampMesh: RashGlMesh by lazy { buildRampMesh() }
    val landslideMesh: RashGlMesh by lazy { buildLandslideMesh() }

    private val modelMat = FloatArray(16)
    private val partMat = FloatArray(16)
    private val mvpMat = FloatArray(16)

    // Mesh shader locations
    var prog = 0
    private var uMvp = 0
    private var uModel = 0
    private var uCamPos = 0
    private var uSunDir = 0
    private var uSunColor = 0
    private var uSkyHorizon = 0
    private var uFogColor = 0
    private var uFogScale = 0
    private var uFogEnabled = 0
    private var uTint = 0
    private var uAddColor = 0
    private var uRoughness = 0
    private var uMetallic = 0
    private var uClearcoat = 0
    private var uSkinStyle = 0
    private var uSkinTex = 0
    private var aPos = 0
    private var aNorm = 0
    private var aCol = 0
    private var activeTextures: RashGlTextures? = null
    private var boundSkinStyle = Int.MIN_VALUE

    fun initGl() {
        prog = RashGlShaders.linkProgram(RashGlShaders.MESH_VERT, RashGlShaders.MESH_FRAG)
        uMvp = GLES20.glGetUniformLocation(prog, "uMvp")
        uModel = GLES20.glGetUniformLocation(prog, "uModel")
        uCamPos = GLES20.glGetUniformLocation(prog, "uCamPos")
        uSunDir = GLES20.glGetUniformLocation(prog, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(prog, "uSunColor")
        uSkyHorizon = GLES20.glGetUniformLocation(prog, "uSkyHorizon")
        uFogColor = GLES20.glGetUniformLocation(prog, "uFogColor")
        uFogScale = GLES20.glGetUniformLocation(prog, "uFogScale")
        uFogEnabled = GLES20.glGetUniformLocation(prog, "uFogEnabled")
        uTint = GLES20.glGetUniformLocation(prog, "uTint")
        uAddColor = GLES20.glGetUniformLocation(prog, "uAddColor")
        uRoughness = GLES20.glGetUniformLocation(prog, "uRoughness")
        uMetallic = GLES20.glGetUniformLocation(prog, "uMetallic")
        uClearcoat = GLES20.glGetUniformLocation(prog, "uClearcoat")
        uSkinStyle = GLES20.glGetUniformLocation(prog, "uSkinStyle")
        uSkinTex = GLES20.glGetUniformLocation(prog, "uSkinTex")
        aPos = GLES20.glGetAttribLocation(prog, "aPos")
        aNorm = GLES20.glGetAttribLocation(prog, "aNormal")
        aCol = GLES20.glGetAttribLocation(prog, "aColor")
        prewarmMeshes()
    }

    fun prewarmMeshes() {
        val allMeshes = listOf(
            torsoMesh,
            upperArmMesh,
            foreArmMesh,
            thighMesh,
            shinBootMesh,
            weaponChainMesh,
            weaponPipeMesh,
            bikeBodyMesh,
            bikeWheelMesh,
            copLightbarMesh,
            taxiSignMesh,
            sedanMesh,
            suvMesh,
            truckMesh,
            carWheelMesh,
            cattleMesh,
            pedestrianMesh,
            dogMesh,
            barricadeMesh,
            roadworkMesh,
            rampMesh,
            landslideMesh
        ) + headMeshes
        for (mesh in allMeshes) {
            mesh.uploadToGpu()
        }
    }

    fun beginPass(
        camX: Float, camY: Float, camZ: Float,
        sunR: Float, sunG: Float, sunB: Float,
        fogR: Float, fogG: Float, fogB: Float, fogScale: Float,
        skyR: Float = sunR * 0.85f, skyG: Float = sunG * 0.85f, skyB: Float = sunB * 0.92f,
        sunDirX: Float = 0.42f, sunDirY: Float = 0.76f, sunDirZ: Float = -0.49f,
        fogEnabled: Boolean = true,
        textures: RashGlTextures? = null
    ) {
        activeTextures = textures
        boundSkinStyle = Int.MIN_VALUE
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uSkinTex, 0)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(uSunDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(uSunColor, sunR, sunG, sunB)
        GLES20.glUniform3f(uSkyHorizon, skyR, skyG, skyB)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogScale, fogScale)
        GLES20.glUniform1f(uFogEnabled, if (fogEnabled) 1f else 0f)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glEnableVertexAttribArray(aCol)
    }

    fun endPass() {
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
        GLES20.glDisableVertexAttribArray(aCol)
        GLES20.glDisable(GLES20.GL_BLEND)
        activeTextures = null
        boundSkinStyle = Int.MIN_VALUE
    }

    private fun drawMesh(
        mesh: RashGlMesh, vpMatrix: FloatArray, mat: FloatArray,
        tr: Float = 1f, tg: Float = 1f, tb: Float = 1f, ta: Float = 1f,
        ar: Float = 0f, ag: Float = 0f, ab: Float = 0f,
        roughness: Float = 0.42f, metallic: Float = 0.10f, clearcoat: Float = 0.0f,
        skinStyle: Float = -1f
    ) {
        val styleInt = if (skinStyle < -0.5f) -1 else skinStyle.toInt().coerceIn(0, 6)
        if (styleInt != boundSkinStyle) {
            val texId = if (styleInt >= 0) activeTextures?.getSkinTex(styleInt) ?: (activeTextures?.whiteTex ?: 0) else (activeTextures?.whiteTex ?: 0)
            if (texId != 0) GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            boundSkinStyle = styleInt
        }
        Matrix.multiplyMM(mvpMat, 0, vpMatrix, 0, mat, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMat, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, mat, 0)
        GLES20.glUniform4f(uTint, tr, tg, tb, ta)
        GLES20.glUniform3f(uAddColor, ar, ag, ab)
        GLES20.glUniform1f(uRoughness, roughness)
        GLES20.glUniform1f(uMetallic, metallic)
        GLES20.glUniform1f(uClearcoat, clearcoat)
        GLES20.glUniform1f(uSkinStyle, skinStyle)
        mesh.draw(aPos, aNorm, aCol)
    }

    private fun skinStyleFor(operatorIndex: Int, isCop: Boolean): Float =
        (if (isCop) 5 else operatorIndex).coerceIn(0, 5).toFloat()

    /**
     * Packages the selected Operator + Superbike + 512x512 Character Skin Atlas PNGs into a
     * valid Khronos glTF 2.0 Binary (.glb) for Google Filament `ModelViewer` PBR rendering.
     */
    fun buildShowcaseGlb(
        operatorIndex: Int,
        bikeR: Float, bikeG: Float, bikeB: Float,
        suitR: Float, suitG: Float, suitB: Float
    ): java.nio.ByteBuffer {
        val parts = ArrayList<RashGlbBuilder.MeshSource>(16)
        fun mat(): FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        fun addPart(mesh: RashGlMesh, m: FloatArray, r: Float, g: Float, b: Float, matIdx: Int) {
            parts.add(RashGlbBuilder.MeshSource(mesh.rawData, m, r, g, b, matIdx))
        }

        // Bike chassis + wheels (placed slightly left & angled toward hero camera)
        val bikeM = mat().apply {
            Matrix.translateM(this, 0, -0.52f, 0f, -0.15f)
            Matrix.rotateM(this, 0, -14f, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, 8f, 0f, 0f, 1f)
        }
        addPart(bikeBodyMesh, bikeM, bikeR, bikeG, bikeB, matIdx = 0)
        for (wz in floatArrayOf(0.76f, -0.72f)) {
            val wm = bikeM.copyOf().apply { Matrix.translateM(this, 0, 0f, 0.31f, wz) }
            addPart(bikeWheelMesh, wm, 1f, 1f, 1f, matIdx = 3)
        }

        // Standing Hero Operator beside Superbike
        val heroM = mat().apply {
            Matrix.translateM(this, 0, 0.50f, 0f, 0.22f)
            Matrix.rotateM(this, 0, 10f, 0f, 1f, 0f)
        }
        for (s in intArrayOf(-1, 1)) {
            val legM = heroM.copyOf().apply {
                Matrix.translateM(this, 0, s * 0.13f, 0.88f, 0f)
                Matrix.rotateM(this, 0, s * 5f, 0f, 0f, 1f)
            }
            addPart(thighMesh, legM, suitR * 0.78f, suitG * 0.78f, suitB * 0.82f, matIdx = 1)
            val bootM = legM.copyOf().apply { Matrix.translateM(this, 0, 0f, -0.44f, 0f) }
            addPart(shinBootMesh, bootM, 0.24f, 0.26f, 0.30f, matIdx = 1)

            val armM = heroM.copyOf().apply {
                Matrix.translateM(this, 0, s * 0.24f, 1.32f, 0f)
                Matrix.rotateM(this, 0, s * 11f, 0f, 0f, 1f)
                Matrix.rotateM(this, 0, -10f, 1f, 0f, 0f)
            }
            addPart(upperArmMesh, armM, suitR, suitG, suitB, matIdx = 1)
            val fArmM = armM.copyOf().apply {
                Matrix.translateM(this, 0, 0f, -0.28f, 0f)
                Matrix.rotateM(this, 0, -24f, 1f, 0f, 0f)
            }
            addPart(foreArmMesh, fArmM, suitR * 0.88f, suitG * 0.88f, suitB * 0.90f, matIdx = 1)
        }
        val torsoM = heroM.copyOf().apply { Matrix.translateM(this, 0, 0f, 0.88f, 0f) }
        addPart(torsoMesh, torsoM, suitR, suitG, suitB, matIdx = 1)
        val headM = torsoM.copyOf().apply { Matrix.translateM(this, 0, 0f, 0.53f, 0.02f) }
        addPart(headMeshes[operatorIndex.coerceIn(0, 4)], headM, 1f, 1f, 1f, matIdx = 2)

        val skinMaps = RashSkinTextures.generateSkinMaps(operatorIndex.coerceIn(0, 5), size = 256)
        val albedoPng = skinMaps.encodeAlbedoPng()
        val roughPng = skinMaps.encodeRoughnessPng()
        skinMaps.albedoBitmap.recycle()
        skinMaps.roughnessBitmap.recycle()

        val materials = listOf(
            RashGlbBuilder.MaterialDef("SuperbikeLacquer", metallicFactor = 0.45f, roughnessFactor = 0.16f, useSkinTextures = false),
            RashGlbBuilder.MaterialDef("OperatorTacticalSkin", metallicFactor = 0.12f, roughnessFactor = 0.62f, useSkinTextures = true),
            RashGlbBuilder.MaterialDef("HelmetVisorShell", metallicFactor = 0.34f, roughnessFactor = 0.18f, useSkinTextures = false),
            RashGlbBuilder.MaterialDef("TireAlloy", metallicFactor = 0.30f, roughnessFactor = 0.52f, useSkinTextures = false)
        )
        return RashGlbBuilder.buildGlb(parts, materials, albedoPng, roughPng)
    }

    /**
     * Draws a sculpted, articulated 3D Operator with realistic PBR surface skin
     * riding a sleek sculpted Superbike.
     */
    fun drawMountedOperatorAndBike(
        vpMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        leanDeg: Float, pitchDeg: Float = 0f, yawDeg: Float = 0f,
        wheelSpinDeg: Float = 0f,
        operatorIndex: Int, isCop: Boolean = false,
        bikeR: Float, bikeG: Float, bikeB: Float,
        suitR: Float, suitG: Float, suitB: Float,
        attackAnim: Float = 0f, attackSide: Int = 1, attackIsKick: Boolean = false,
        weapon: RashWeapon = RashWeapon.FISTS,
        alpha: Float = 1f, hitAdd: Float = 0f,
        detailLod: Boolean = true
    ) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        if (leanDeg != 0f) Matrix.rotateM(modelMat, 0, -leanDeg, 0f, 0f, 1f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)

        // 1. Sleek Superbike Body + Front/Rear spinning wheels
        drawMesh(bikeBodyMesh, vpMatrix, modelMat, bikeR, bikeG, bikeB, alpha, hitAdd, hitAdd * 0.7f, hitAdd * 0.3f, roughness = 0.14f, metallic = 0.40f, clearcoat = 1.0f, skinStyle = -1f)
        if (isCop) {
            drawMesh(copLightbarMesh, vpMatrix, modelMat, 1f, 1f, 1f, alpha, hitAdd, hitAdd * 0.5f, hitAdd * 0.5f, roughness = 0.12f, metallic = 0.25f, clearcoat = 1.0f, skinStyle = -1f)
        }
        if (detailLod) {
            drawBikeWheel(vpMatrix, modelMat, 0.76f, wheelSpinDeg, alpha)
            drawBikeWheel(vpMatrix, modelMat, -0.72f, wheelSpinDeg, alpha)
        }

        // 2. Sculpted 3D Operator seated over the tank in racing tuck
        val skinStyle = skinStyleFor(operatorIndex, isCop)
        val opHead = headMeshes[(if (isCop) 5 else operatorIndex).coerceIn(0, headMeshes.lastIndex)]
        val ext = computeStrikeExt(attackAnim)

        System.arraycopy(modelMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, 0f, 0.86f, -0.08f)
        val torsoTwist = if (attackAnim > 0.02f) attackSide * ext * 20f else 0f
        Matrix.rotateM(partMat, 0, -24f, 1f, 0f, 0f)
        if (torsoTwist != 0f) Matrix.rotateM(partMat, 0, -torsoTwist, 0f, 1f, 0f)
        drawMesh(torsoMesh, vpMatrix, partMat, suitR, suitG, suitB, alpha, hitAdd * 0.7f, hitAdd * 0.5f, hitAdd * 0.2f, roughness = 0.66f, metallic = 0.08f, clearcoat = 0.08f, skinStyle = skinStyle)

        Matrix.translateM(partMat, 0, 0f, 0.52f, 0.02f)
        Matrix.rotateM(partMat, 0, 20f, 1f, 0f, 0f)
        drawMesh(opHead, vpMatrix, partMat, 1f, 1f, 1f, alpha, hitAdd * 0.6f, hitAdd * 0.5f, hitAdd * 0.3f, roughness = 0.22f, metallic = 0.28f, clearcoat = 0.85f, skinStyle = skinStyle)

        if (detailLod || attackAnim > 0.02f) {
            drawRiderArm(vpMatrix, modelMat, side = -1, attacking = !attackIsKick && attackAnim > 0.02f && attackSide < 0, ext = ext, weapon = weapon, r = suitR, g = suitG, b = suitB, alpha = alpha, skinStyle = skinStyle)
            drawRiderArm(vpMatrix, modelMat, side = 1, attacking = !attackIsKick && attackAnim > 0.02f && attackSide > 0, ext = ext, weapon = weapon, r = suitR, g = suitG, b = suitB, alpha = alpha, skinStyle = skinStyle)

            drawRiderLeg(vpMatrix, modelMat, side = -1, kicking = attackIsKick && attackAnim > 0.02f && attackSide < 0, ext = ext, r = suitR * 0.72f, g = suitG * 0.72f, b = suitB * 0.76f, alpha = alpha, skinStyle = skinStyle)
            drawRiderLeg(vpMatrix, modelMat, side = 1, kicking = attackIsKick && attackAnim > 0.02f && attackSide > 0, ext = ext, r = suitR * 0.72f, g = suitG * 0.72f, b = suitB * 0.76f, alpha = alpha, skinStyle = skinStyle)
        }
    }

    /**
     * Interactive 360° 3D showcase of the selected Operator standing heroically
     * beside their Superbike in the Lobby & Garage with their full tactical skin.
     */
    fun drawLobbyShowcase(
        vpMatrix: FloatArray,
        yawDeg: Float, timeSec: Float,
        operatorIndex: Int,
        bikeR: Float, bikeG: Float, bikeB: Float,
        suitR: Float, suitG: Float, suitB: Float
    ) {
        val skinStyle = skinStyleFor(operatorIndex, isCop = false)

        Matrix.setIdentityM(modelMat, 0)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMat, 0, -0.52f, 0f, -0.15f)
        Matrix.rotateM(modelMat, 0, -14f, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, 8f, 0f, 0f, 1f)
        drawMesh(bikeBodyMesh, vpMatrix, modelMat, bikeR, bikeG, bikeB, 1f, roughness = 0.14f, metallic = 0.42f, clearcoat = 1.0f, skinStyle = -1f)
        drawBikeWheel(vpMatrix, modelMat, 0.76f, 0f, 1f)
        drawBikeWheel(vpMatrix, modelMat, -0.72f, 0f, 1f)

        val breath = sin(timeSec * 2.2f) * 0.014f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMat, 0, 0.50f, 0f, 0.22f)
        Matrix.rotateM(modelMat, 0, 10f, 0f, 1f, 0f)

        for (s in intArrayOf(-1, 1)) {
            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, s * 0.13f, 0.88f, 0f)
            Matrix.rotateM(partMat, 0, s * 5f, 0f, 0f, 1f)
            drawMesh(thighMesh, vpMatrix, partMat, suitR * 0.74f, suitG * 0.74f, suitB * 0.78f, 1f, roughness = 0.72f, metallic = 0.04f, skinStyle = skinStyle)
            Matrix.translateM(partMat, 0, 0f, -0.44f, 0f)
            drawMesh(shinBootMesh, vpMatrix, partMat, 0.22f, 0.24f, 0.28f, 1f, roughness = 0.46f, metallic = 0.18f, clearcoat = 0.28f, skinStyle = skinStyle)
        }

        System.arraycopy(modelMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, 0f, 0.88f + breath, 0f)
        drawMesh(torsoMesh, vpMatrix, partMat, suitR, suitG, suitB, 1f, roughness = 0.66f, metallic = 0.08f, clearcoat = 0.08f, skinStyle = skinStyle)

        Matrix.translateM(partMat, 0, 0f, 0.53f, 0.02f)
        Matrix.rotateM(partMat, 0, sin(timeSec * 0.9f) * 8f, 0f, 1f, 0f)
        val opHead = headMeshes[operatorIndex.coerceIn(0, 4)]
        drawMesh(opHead, vpMatrix, partMat, 1f, 1f, 1f, 1f, roughness = 0.20f, metallic = 0.30f, clearcoat = 0.88f, skinStyle = skinStyle)

        for (s in intArrayOf(-1, 1)) {
            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, s * 0.24f, 1.32f + breath, 0f)
            Matrix.rotateM(partMat, 0, s * 11f, 0f, 0f, 1f)
            Matrix.rotateM(partMat, 0, -10f, 1f, 0f, 0f)
            drawMesh(upperArmMesh, vpMatrix, partMat, suitR, suitG, suitB, 1f, roughness = 0.68f, metallic = 0.06f, skinStyle = skinStyle)
            Matrix.translateM(partMat, 0, 0f, -0.28f, 0f)
            Matrix.rotateM(partMat, 0, -24f, 1f, 0f, 0f)
            drawMesh(foreArmMesh, vpMatrix, partMat, suitR * 0.85f, suitG * 0.85f, suitB * 0.88f, 1f, roughness = 0.58f, metallic = 0.12f, skinStyle = skinStyle)
        }
    }

    /**
     * Full 3D separated superbike wipeout + tumbling aerial operator ragdoll.
     */
    fun drawWreckedOperatorAndBike(
        vpMatrix: FloatArray,
        x: Float, groundY: Float, z: Float,
        elapsed: Float, side: Float,
        operatorIndex: Int, isCop: Boolean,
        bikeR: Float, bikeG: Float, bikeB: Float,
        suitR: Float, suitG: Float, suitB: Float,
        alpha: Float
    ) {
        val skinStyle = skinStyleFor(operatorIndex, isCop)

        val bikeX = x - side * (elapsed * 0.45f).coerceAtMost(1.35f)
        val bikeRoll = side * (86f + elapsed * 18f).coerceAtMost(112f)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, bikeX, groundY + 0.26f, z)
        Matrix.rotateM(modelMat, 0, elapsed * 35f * side, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, bikeRoll, 0f, 0f, 1f)
        drawMesh(bikeBodyMesh, vpMatrix, modelMat, bikeR, bikeG, bikeB, alpha, roughness = 0.22f, metallic = 0.36f, clearcoat = 0.85f, skinStyle = -1f)
        drawBikeWheel(vpMatrix, modelMat, 0.76f, elapsed * 900f, alpha)
        drawBikeWheel(vpMatrix, modelMat, -0.72f, elapsed * 900f, alpha)

        val riderX = x + side * (0.45f + elapsed * 1.65f).coerceAtMost(3.4f)
        val bounceY = when {
            elapsed < 0.78f -> sin(elapsed / 0.78f * PI).toFloat() * 1.95f
            elapsed < 1.24f -> sin((elapsed - 0.78f) / 0.46f * PI).toFloat() * 0.64f
            else -> 0f
        }
        val riderPitch = if (elapsed < 1.24f) elapsed * 360f else 430f + (elapsed - 1.24f) * 32f
        val riderRoll = side * elapsed * 240f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, riderX, groundY + 0.34f + bounceY, z + 0.18f)
        Matrix.rotateM(modelMat, 0, riderRoll, 0f, 0f, 1f)
        Matrix.rotateM(modelMat, 0, riderPitch, 1f, 0f, 0f)
        drawMesh(torsoMesh, vpMatrix, modelMat, suitR, suitG, suitB, alpha, roughness = 0.68f, metallic = 0.06f, skinStyle = skinStyle)

        System.arraycopy(modelMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, 0f, 0.50f, 0f)
        val opHead = headMeshes[(if (isCop) 5 else operatorIndex).coerceIn(0, headMeshes.lastIndex)]
        drawMesh(opHead, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.22f, metallic = 0.28f, clearcoat = 0.85f, skinStyle = skinStyle)

        for (s in intArrayOf(-1, 1)) {
            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, s * 0.24f, 0.42f, 0f)
            Matrix.rotateM(partMat, 0, s * 58f, 0f, 0f, 1f)
            drawMesh(upperArmMesh, vpMatrix, partMat, suitR, suitG, suitB, alpha, roughness = 0.68f, skinStyle = skinStyle)
            Matrix.translateM(partMat, 0, 0f, -0.28f, 0f)
            drawMesh(foreArmMesh, vpMatrix, partMat, suitR * 0.85f, suitG * 0.85f, suitB * 0.88f, alpha, roughness = 0.60f, skinStyle = skinStyle)

            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, s * 0.13f, -0.02f, 0f)
            Matrix.rotateM(partMat, 0, s * 32f, 0f, 0f, 1f)
            drawMesh(thighMesh, vpMatrix, partMat, suitR * 0.72f, suitG * 0.72f, suitB * 0.76f, alpha, roughness = 0.72f, skinStyle = skinStyle)
            Matrix.translateM(partMat, 0, 0f, -0.42f, 0f)
            drawMesh(shinBootMesh, vpMatrix, partMat, 0.22f, 0.24f, 0.28f, alpha, roughness = 0.46f, skinStyle = skinStyle)
        }
    }

    fun drawTrafficCar(
        vpMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        oncoming: Boolean, isSuv: Boolean, isTruck: Boolean,
        wheelSpinDeg: Float,
        r: Float, g: Float, b: Float,
        alpha: Float,
        detailLod: Boolean = true,
        isTaxi: Boolean = false,
        isPolice: Boolean = false
    ) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        if (oncoming) Matrix.rotateM(modelMat, 0, 180f, 0f, 1f, 0f)
        val mesh = when {
            isTruck -> truckMesh
            isSuv -> suvMesh
            else -> sedanMesh
        }
        val carR = if (isTaxi) 0.98f else if (isPolice) 0.12f else r
        val carG = if (isTaxi) 0.74f else if (isPolice) 0.14f else g
        val carB = if (isTaxi) 0.12f else if (isPolice) 0.18f else b
        drawMesh(
            mesh, vpMatrix, modelMat, carR, carG, carB, alpha,
            roughness = if (isTruck) 0.32f else 0.16f,
            metallic = if (isTruck) 0.24f else 0.44f,
            clearcoat = if (isTruck) 0.38f else 0.96f,
            skinStyle = -1f
        )
        if (isTaxi) {
            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, 0f, if (isSuv) 1.76f else 1.50f, if (isSuv) -0.45f else -0.18f)
            drawMesh(taxiSignMesh, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.22f, metallic = 0.10f, clearcoat = 0.85f, skinStyle = -1f)
        }
        if (isPolice) {
            System.arraycopy(modelMat, 0, partMat, 0, 16)
            Matrix.translateM(partMat, 0, 0f, if (isSuv) 1.74f else 1.48f, if (isSuv) -0.45f else -0.18f)
            drawMesh(copLightbarMesh, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.14f, metallic = 0.25f, clearcoat = 1.0f, skinStyle = -1f)
        }

        if (!detailLod) return
        val wx = if (isTruck) 1.04f else if (isSuv) 0.96f else 0.86f
        val fz = if (isTruck) 1.56f else 1.32f
        val rz = if (isTruck) -1.52f else -1.30f
        for (sx in floatArrayOf(-wx, wx)) {
            for (sz in floatArrayOf(fz, rz)) {
                System.arraycopy(modelMat, 0, partMat, 0, 16)
                Matrix.translateM(partMat, 0, sx, 0.35f, sz)
                Matrix.rotateM(partMat, 0, wheelSpinDeg, 1f, 0f, 0f)
                drawMesh(carWheelMesh, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.60f, metallic = 0.26f, skinStyle = -1f)
            }
        }
    }

    fun drawHazard3D(
        vpMatrix: FloatArray,
        mesh: RashGlMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        alpha: Float = 1f,
        roughness: Float = 0.60f,
        metallic: Float = 0.08f,
        clearcoat: Float = 0.12f
    ) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        val style = if (mesh === pedestrianMesh) 6f else -1f
        drawMesh(mesh, vpMatrix, modelMat, r, g, b, alpha, roughness = roughness, metallic = metallic, clearcoat = clearcoat, skinStyle = style)
    }

    private fun drawBikeWheel(vpMatrix: FloatArray, base: FloatArray, localZ: Float, spinDeg: Float, alpha: Float) {
        System.arraycopy(base, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, 0f, 0.31f, localZ)
        Matrix.rotateM(partMat, 0, spinDeg, 1f, 0f, 0f)
        drawMesh(bikeWheelMesh, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.56f, metallic = 0.32f, clearcoat = 0.06f, skinStyle = -1f)
    }

    private fun drawRiderArm(
        vpMatrix: FloatArray, base: FloatArray, side: Int,
        attacking: Boolean, ext: Float, weapon: RashWeapon,
        r: Float, g: Float, b: Float, alpha: Float, skinStyle: Float
    ) {
        System.arraycopy(base, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, side * 0.23f, 1.24f, 0.08f)
        if (attacking) {
            Matrix.rotateM(partMat, 0, side * (86f * ext + 18f), 0f, 0f, 1f)
            Matrix.rotateM(partMat, 0, -20f * ext, 0f, 1f, 0f)
        } else {
            Matrix.rotateM(partMat, 0, side * 16f, 0f, 0f, 1f)
            Matrix.rotateM(partMat, 0, -52f, 1f, 0f, 0f)
        }
        drawMesh(upperArmMesh, vpMatrix, partMat, r, g, b, alpha, roughness = 0.68f, metallic = 0.06f, skinStyle = skinStyle)
        Matrix.translateM(partMat, 0, 0f, -0.27f, 0f)
        if (!attacking) Matrix.rotateM(partMat, 0, -28f, 1f, 0f, 0f)
        drawMesh(foreArmMesh, vpMatrix, partMat, r * 0.86f, g * 0.86f, b * 0.88f, alpha, roughness = 0.58f, metallic = 0.14f, skinStyle = skinStyle)

        if (attacking && (weapon == RashWeapon.CHAIN || weapon == RashWeapon.PIPE)) {
            Matrix.translateM(partMat, 0, 0f, -0.28f, 0f)
            val wMesh = if (weapon == RashWeapon.CHAIN) weaponChainMesh else weaponPipeMesh
            drawMesh(wMesh, vpMatrix, partMat, 1f, 1f, 1f, alpha, roughness = 0.16f, metallic = 0.94f, clearcoat = 0.45f, skinStyle = -1f)
        }
    }

    private fun drawRiderLeg(
        vpMatrix: FloatArray, base: FloatArray, side: Int,
        kicking: Boolean, ext: Float,
        r: Float, g: Float, b: Float, alpha: Float, skinStyle: Float
    ) {
        System.arraycopy(base, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, side * 0.14f, 0.84f, -0.06f)
        if (kicking) {
            Matrix.rotateM(partMat, 0, side * (88f * ext + 16f), 0f, 0f, 1f)
        } else {
            Matrix.rotateM(partMat, 0, side * 22f, 0f, 0f, 1f)
            Matrix.rotateM(partMat, 0, -48f, 1f, 0f, 0f)
        }
        drawMesh(thighMesh, vpMatrix, partMat, r, g, b, alpha, roughness = 0.72f, metallic = 0.04f, skinStyle = skinStyle)
        Matrix.translateM(partMat, 0, 0f, -0.42f, 0f)
        if (!kicking) Matrix.rotateM(partMat, 0, 72f, 1f, 0f, 0f)
        drawMesh(shinBootMesh, vpMatrix, partMat, 0.22f, 0.24f, 0.28f, alpha, roughness = 0.46f, metallic = 0.18f, clearcoat = 0.25f, skinStyle = skinStyle)
    }

    private fun computeStrikeExt(attackAnim: Float): Float {
        if (attackAnim <= 0.02f) return 0f
        val t = (1f - attackAnim).coerceIn(0f, 1f)
        return when {
            t < 0.20f -> (t / 0.20f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
            t < 0.56f -> 1f + sin((t - 0.20f) / 0.36f * PI).toFloat() * 0.06f
            else -> (1f - (t - 0.56f) / 0.44f).coerceIn(0f, 1f)
        }
    }

    // --- ORGANIC SCULPTED PROCEDURAL 3D MESH BUILDERS ---

    private fun buildTorsoWithLevel3Rig() = RashGlMeshBuilder(2600).apply {
        // Sculpted athletic V-tapered human torso (10-sided smooth normal rings)
        addLoftedRingsY(
            cx = 0f,
            sides = 10,
            rings = listOf(
                LoftRingY(0.00f, 0.00f, 0.165f, 0.105f, 0.84f, 0.84f, 0.88f),
                LoftRingY(0.11f, 0.006f, 0.152f, 0.098f, 0.88f, 0.88f, 0.92f),
                LoftRingY(0.24f, 0.012f, 0.186f, 0.118f, 0.92f, 0.92f, 0.95f),
                LoftRingY(0.36f, 0.016f, 0.218f, 0.128f, 0.95f, 0.95f, 0.98f),
                LoftRingY(0.46f, 0.008f, 0.182f, 0.105f, 0.90f, 0.90f, 0.94f),
                LoftRingY(0.54f, 0.005f, 0.072f, 0.070f, 0.24f, 0.26f, 0.28f)
            )
        )
        // Contoured curved Kevlar chest & back carrier rig
        addLoftedRingsY(
            cx = 0f,
            sides = 10,
            rings = listOf(
                LoftRingY(0.12f, 0.008f, 0.162f, 0.122f, 0.20f, 0.23f, 0.26f),
                LoftRingY(0.26f, 0.014f, 0.184f, 0.140f, 0.23f, 0.26f, 0.29f),
                LoftRingY(0.41f, 0.012f, 0.156f, 0.124f, 0.22f, 0.25f, 0.28f)
            )
        )
        // Catmull-Clark subdivided chest pouch cluster & tactical belt
        addSubdividedBox(0f, 0.14f, 0.140f, 0.19f, 0.092f, 0.036f, 0.28f, 0.31f, 0.27f, iterations = 1)
        addCylinderY(0f, 0.015f, 0.005f, 0.165f, 0.155f, 0.055f, sides = 10, r = 0.16f, g = 0.18f, b = 0.21f)

        // Sculpted contoured backpack + cylindrical bedroll + radio whip antenna
        addLoftedRingsY(
            cx = 0f,
            sides = 8,
            rings = listOf(
                LoftRingY(0.10f, -0.195f, 0.155f, 0.082f, 0.24f, 0.27f, 0.22f),
                LoftRingY(0.28f, -0.210f, 0.172f, 0.095f, 0.28f, 0.31f, 0.25f),
                LoftRingY(0.44f, -0.185f, 0.125f, 0.068f, 0.24f, 0.27f, 0.22f)
            )
        )
        addEllipsoid(0f, 0.455f, -0.195f, 0.135f, 0.046f, 0.050f, stacks = 4, slices = 8, r = 0.46f, g = 0.42f, b = 0.32f)
        addCylinderY(0.125f, 0.40f, -0.21f, 0.008f, 0.005f, 0.26f, sides = 6, r = 0.14f, g = 0.16f, b = 0.20f)
    }.build()

    // 0. Iconic Spetsnaz Level-3 Titanium Welded Helm
    private fun buildHeadSpetsnazLvl3() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.12f, 0f, 0.134f, 0.146f, 0.150f, stacks = 6, slices = 10, r = 0.88f, g = 0.90f, b = 0.88f)
        addCurvedVisorArc(0f, 0.03f, 0.01f, 0.142f, 0.155f, 0.00f, 0.135f, halfAngleDeg = 68f, slices = 7, r = 0.26f, g = 0.29f, b = 0.32f)
        addCurvedVisorArc(0f, 0.115f, 0.016f, 0.148f, 0.162f, 0.00f, 0.034f, halfAngleDeg = 52f, slices = 6, r = 0.06f, g = 0.08f, b = 0.11f)
        addCurvedVisorArc(0f, 0.122f, 0.019f, 0.150f, 0.164f, 0.00f, 0.014f, halfAngleDeg = 38f, slices = 5, r = 0.72f, g = 0.86f, b = 1.0f)
    }.build()

    // 1. Night-Ops FAST Helmet + Curved Balaclava + Cylindrical Dual-Tube NVG
    private fun buildHeadNightOpsNvg() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.09f, 0.01f, 0.118f, 0.125f, 0.128f, stacks = 5, slices = 9, r = 0.20f, g = 0.23f, b = 0.28f)
        addEllipsoid(0f, 0.145f, -0.005f, 0.135f, 0.115f, 0.148f, stacks = 6, slices = 10, r = 0.84f, g = 0.88f, b = 0.94f)
        addCurvedVisorArc(0f, 0.04f, 0.018f, 0.126f, 0.132f, 0.00f, 0.068f, halfAngleDeg = 56f, slices = 6, r = 0.14f, g = 0.16f, b = 0.20f)
        addCylinderY(-0.044f, 0.135f, 0.155f, 0.022f, 0.020f, 0.055f, sides = 6, r = 0.16f, g = 0.18f, b = 0.22f)
        addCylinderY(0.044f, 0.135f, 0.155f, 0.022f, 0.020f, 0.055f, sides = 6, r = 0.16f, g = 0.18f, b = 0.22f)
        addEllipsoid(-0.044f, 0.152f, 0.172f, 0.021f, 0.021f, 0.022f, stacks = 4, slices = 6, r = 0.22f, g = 0.95f, b = 1.0f)
        addEllipsoid(0.044f, 0.152f, 0.172f, 0.021f, 0.021f, 0.022f, stacks = 4, slices = 6, r = 0.22f, g = 0.95f, b = 1.0f)
    }.build()

    // 2. Lone Wolf Sculpted Human Face + Cap + Curved Amber Shades & Crimson Bandana
    private fun buildHeadLoneWolf() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.11f, 0.005f, 0.114f, 0.136f, 0.126f, stacks = 6, slices = 10, r = 0.78f, g = 0.58f, b = 0.44f)
        addEllipsoid(0f, 0.168f, -0.008f, 0.124f, 0.088f, 0.134f, stacks = 5, slices = 9, r = 0.88f, g = 0.84f, b = 0.76f)
        addCurvedVisorArc(0f, 0.145f, 0.04f, 0.134f, 0.165f, -0.01f, 0.018f, halfAngleDeg = 60f, slices = 6, r = 0.32f, g = 0.28f, b = 0.22f)
        addCurvedVisorArc(0f, 0.105f, 0.012f, 0.122f, 0.130f, 0.00f, 0.036f, halfAngleDeg = 55f, slices = 6, r = 1.0f, g = 0.74f, b = 0.20f)
        addCurvedVisorArc(0f, 0.025f, 0.010f, 0.124f, 0.132f, -0.015f, 0.068f, halfAngleDeg = 72f, slices = 7, r = 0.76f, g = 0.18f, b = 0.22f)
    }.build()

    // 3. Ghillie Scout Organic Hood + Sculpted Foliage Drape
    private fun buildHeadGhillieScout() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.12f, 0f, 0.136f, 0.145f, 0.148f, stacks = 6, slices = 10, r = 0.84f, g = 0.90f, b = 0.82f)
        addEllipsoid(-0.095f, 0.18f, -0.035f, 0.068f, 0.058f, 0.078f, stacks = 4, slices = 7, r = 0.32f, g = 0.44f, b = 0.24f)
        addEllipsoid(0.095f, 0.175f, -0.040f, 0.068f, 0.058f, 0.078f, stacks = 4, slices = 7, r = 0.22f, g = 0.34f, b = 0.18f)
        addEllipsoid(0f, 0.23f, -0.02f, 0.095f, 0.052f, 0.098f, stacks = 4, slices = 7, r = 0.36f, g = 0.48f, b = 0.26f)
        addCurvedVisorArc(0f, 0.08f, 0.012f, 0.138f, 0.148f, 0.00f, 0.062f, halfAngleDeg = 60f, slices = 6, r = 0.14f, g = 0.18f, b = 0.14f)
        addEllipsoid(0.042f, 0.125f, 0.145f, 0.028f, 0.024f, 0.022f, stacks = 4, slices = 6, r = 0.98f, g = 0.78f, b = 0.24f)
    }.build()

    // 4. Apex Marshal Crimson Carbon Aero Helm + Iridium Mirror Visor
    private fun buildHeadApexMarshal() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.12f, -0.01f, 0.130f, 0.138f, 0.158f, stacks = 6, slices = 10, r = 0.90f, g = 0.88f, b = 0.90f)
        addEllipsoid(0f, 0.22f, -0.04f, 0.032f, 0.036f, 0.13f, stacks = 4, slices = 7, r = 1.0f, g = 0.82f, b = 0.30f)
        addCurvedVisorArc(0f, 0.092f, 0.006f, 0.136f, 0.160f, 0.00f, 0.072f, halfAngleDeg = 68f, slices = 7, r = 1.0f, g = 0.84f, b = 0.34f)
        addCurvedVisorArc(0f, 0.032f, 0.008f, 0.128f, 0.152f, 0.00f, 0.056f, halfAngleDeg = 60f, slices = 6, r = 0.14f, g = 0.16f, b = 0.20f)
    }.build()

    // 5. Highway Patrol Enforcer Helmet
    private fun buildHeadPolicePatrol() = RashGlMeshBuilder(1400).apply {
        addEllipsoid(0f, 0.12f, 0f, 0.132f, 0.140f, 0.146f, stacks = 6, slices = 10, r = 0.94f, g = 0.95f, b = 0.98f)
        addEllipsoid(0f, 0.195f, 0.01f, 0.088f, 0.045f, 0.125f, stacks = 4, slices = 7, r = 0.12f, g = 0.22f, b = 0.48f)
        addCurvedVisorArc(0f, 0.095f, 0.008f, 0.136f, 0.148f, 0.00f, 0.068f, halfAngleDeg = 66f, slices = 7, r = 0.12f, g = 0.18f, b = 0.28f)
    }.build()

    private fun buildUpperArm() = RashGlMeshBuilder(600).apply {
        addSculptedCapsuleY(0f, -0.26f, 0f, 0.054f, 0.072f, 0.068f, 0.26f, sides = 8, r = 0.88f, g = 0.88f, b = 0.92f)
        addEllipsoid(0f, -0.02f, 0f, 0.084f, 0.065f, 0.086f, stacks = 4, slices = 7, r = 0.22f, g = 0.25f, b = 0.29f)
    }.build()

    private fun buildForeArmGlove() = RashGlMeshBuilder(650).apply {
        addSculptedCapsuleY(0f, -0.25f, 0f, 0.042f, 0.058f, 0.054f, 0.25f, sides = 8, r = 0.84f, g = 0.86f, b = 0.90f)
        addEllipsoid(0f, -0.01f, -0.022f, 0.056f, 0.052f, 0.048f, stacks = 4, slices = 6, r = 0.20f, g = 0.22f, b = 0.26f)
        addEllipsoid(0f, -0.29f, 0.012f, 0.048f, 0.058f, 0.054f, stacks = 4, slices = 6, r = 0.16f, g = 0.18f, b = 0.21f)
    }.build()

    private fun buildThighArmor() = RashGlMeshBuilder(600).apply {
        addSculptedCapsuleY(0f, -0.41f, 0f, 0.072f, 0.098f, 0.094f, 0.41f, sides = 8, r = 0.86f, g = 0.86f, b = 0.90f)
        addEllipsoid(0f, -0.21f, 0.045f, 0.066f, 0.082f, 0.046f, stacks = 4, slices = 6, r = 0.24f, g = 0.26f, b = 0.28f)
    }.build()

    private fun buildShinBoot() = RashGlMeshBuilder(700).apply {
        addEllipsoid(0f, -0.02f, 0.048f, 0.068f, 0.068f, 0.048f, stacks = 4, slices = 6, r = 0.20f, g = 0.22f, b = 0.26f)
        addSculptedCapsuleY(0f, -0.40f, 0f, 0.056f, 0.076f, 0.070f, 0.40f, sides = 8, r = 0.24f, g = 0.26f, b = 0.30f)
        addEllipsoid(0f, -0.44f, 0.068f, 0.068f, 0.054f, 0.132f, stacks = 4, slices = 7, r = 0.18f, g = 0.20f, b = 0.24f)
    }.build()

    private fun buildWeaponChain() = RashGlMeshBuilder(600).apply {
        for (i in 0 until 7) {
            addEllipsoid(if (i % 2 == 0) 0.015f else -0.015f, -i * 0.10f - 0.05f, 0f, 0.028f, 0.062f, 0.024f, stacks = 5, slices = 8, r = 0.80f, g = 0.88f, b = 0.96f)
        }
    }.build()

    private fun buildWeaponPipe() = RashGlMeshBuilder(500).apply {
        addCylinderY(0f, -0.78f, 0f, 0.032f, 0.038f, 0.78f, sides = 10, r = 0.82f, g = 0.86f, b = 0.90f)
        addCylinderY(0f, -0.80f, 0f, 0.052f, 0.052f, 0.12f, sides = 10, r = 0.92f, g = 0.32f, b = 0.24f)
    }.build()

    private fun buildSuperbikeBody() = RashGlMeshBuilder(3600).apply {
        // Dark tubular frame + sculptural crankcase + rear swingarm
        addTaperedBox(0f, 0.44f, 0.02f, 0.28f, 0.30f, 0.82f, 0.92f, 0.95f, 0.14f, 0.16f, 0.20f)
        addEllipsoid(0f, 0.36f, 0.08f, 0.19f, 0.12f, 0.22f, stacks = 6, slices = 12, r = 0.44f, g = 0.48f, b = 0.54f)
        addTaperedBox(-0.14f, 0.32f, -0.46f, 0.052f, 0.075f, 0.58f, 0.85f, 0.92f, 0.34f, 0.38f, 0.44f)
        addTaperedBox(0.14f, 0.32f, -0.46f, 0.052f, 0.075f, 0.58f, 0.85f, 0.92f, 0.34f, 0.38f, 0.44f)

        // Gold inverted USD front forks + sculpted aero fender
        addCylinderY(-0.11f, 0.31f, 0.62f, 0.028f, 0.028f, 0.68f, sides = 6, r = 0.90f, g = 0.74f, b = 0.28f)
        addCylinderY(0.11f, 0.31f, 0.62f, 0.028f, 0.028f, 0.68f, sides = 6, r = 0.90f, g = 0.74f, b = 0.28f)
        addEllipsoid(0f, 0.58f, 0.76f, 0.115f, 0.042f, 0.20f, stacks = 4, slices = 7, r = 0.92f, g = 0.92f, b = 0.96f)

        // Sleek MotoGP lofted aero fairing from pointed tail cowl -> sculpted tank -> shark nose!
        addLoftedProfileZ(
            listOf(
                LoftProfileZ(-0.88f, 0.80f, 0.93f, 0.05f, 0.09f, 0.90f, 0.90f, 0.94f),
                LoftProfileZ(-0.46f, 0.72f, 0.86f, 0.14f, 0.15f, 0.16f, 0.18f, 0.22f), // scooped rider saddle
                LoftProfileZ(-0.08f, 0.68f, 0.89f, 0.16f, 0.19f, 0.94f, 0.94f, 0.98f), // muscular fuel tank rear
                LoftProfileZ(0.22f, 0.34f, 0.96f, 0.18f, 0.23f, 0.95f, 0.95f, 0.98f),  // tank crest + side cowls
                LoftProfileZ(0.58f, 0.38f, 0.94f, 0.16f, 0.22f, 0.95f, 0.95f, 0.98f),  // front aero shoulders
                LoftProfileZ(0.90f, 0.58f, 0.80f, 0.07f, 0.11f, 0.92f, 0.92f, 0.96f)   // sharp shark nose intake
            )
        )
        // Curved double-bubble smoked windscreen + aero mirrors
        addEllipsoid(0f, 1.00f, 0.52f, 0.15f, 0.11f, 0.19f, stacks = 4, slices = 8, r = 0.09f, g = 0.13f, b = 0.20f)
        addEllipsoid(-0.27f, 0.98f, 0.56f, 0.075f, 0.025f, 0.036f, stacks = 3, slices = 6, r = 0.16f, g = 0.18f, b = 0.22f)
        addEllipsoid(0.27f, 0.98f, 0.56f, 0.075f, 0.025f, 0.036f, stacks = 3, slices = 6, r = 0.16f, g = 0.18f, b = 0.22f)

        // Glowing twin LED projector lenses + red LED tailstrip + twin titanium exhaust cans
        addEllipsoid(-0.085f, 0.75f, 0.88f, 0.042f, 0.028f, 0.032f, stacks = 3, slices = 6, r = 1.0f, g = 0.96f, b = 0.86f)
        addEllipsoid(0.085f, 0.75f, 0.88f, 0.042f, 0.028f, 0.032f, stacks = 3, slices = 6, r = 1.0f, g = 0.96f, b = 0.86f)
        addEllipsoid(0f, 0.87f, -0.89f, 0.075f, 0.026f, 0.032f, stacks = 3, slices = 6, r = 1.0f, g = 0.16f, b = 0.20f)
        addSculptedCapsuleY(-0.14f, 0.56f, -0.68f, 0.042f, 0.048f, 0.038f, 0.22f, sides = 7, r = 0.68f, g = 0.72f, b = 0.78f)
        addSculptedCapsuleY(0.14f, 0.56f, -0.68f, 0.042f, 0.048f, 0.038f, 0.22f, sides = 7, r = 0.68f, g = 0.72f, b = 0.78f)
    }.build()

    private fun buildCopLightbar() = RashGlMeshBuilder(300).apply {
        addCylinderY(0f, 0.94f, -0.78f, 0.022f, 0.022f, 0.34f, sides = 6, r = 0.22f, g = 0.24f, b = 0.28f)
        addEllipsoid(-0.075f, 1.28f, -0.78f, 0.055f, 0.038f, 0.042f, stacks = 4, slices = 6, r = 1.0f, g = 0.16f, b = 0.24f)
        addEllipsoid(0.075f, 1.28f, -0.78f, 0.055f, 0.038f, 0.042f, stacks = 4, slices = 6, r = 0.18f, g = 0.48f, b = 1.0f)
    }.build()

    private fun buildCarMesh(isSuv: Boolean) = RashGlMeshBuilder(1600).apply {
        val hw = if (isSuv) 1.02f else 0.92f
        val roofY = if (isSuv) 1.66f else 1.42f
        val beltY = if (isSuv) 1.08f else 0.92f
        val halfL = if (isSuv) 2.24f else 2.12f

        addLoftedProfileZ(
            listOf(
                LoftProfileZ(-halfL, 0.34f, beltY * 0.94f, hw * 0.86f, hw * 0.82f, 0.90f, 0.90f, 0.94f),
                LoftProfileZ(if (isSuv) -1.65f else -1.32f, 0.30f, beltY, hw, hw * 0.94f, 0.94f, 0.94f, 0.96f),
                LoftProfileZ(if (isSuv) -1.35f else -0.88f, 0.30f, roofY, hw * 0.98f, hw * 0.72f, 0.16f, 0.22f, 0.30f, 0.86f, 0.88f, 0.92f),
                LoftProfileZ(0.45f, 0.30f, roofY, hw, hw * 0.74f, 0.94f, 0.94f, 0.96f, 0.88f, 0.90f, 0.94f),
                LoftProfileZ(1.02f, 0.30f, beltY, hw * 0.98f, hw * 0.94f, 0.16f, 0.22f, 0.30f, 0.92f, 0.92f, 0.96f),
                LoftProfileZ(halfL - 0.18f, 0.30f, beltY * 0.88f, hw * 0.90f, hw * 0.84f, 0.94f, 0.94f, 0.96f),
                LoftProfileZ(halfL, 0.36f, beltY * 0.76f, hw * 0.78f, hw * 0.72f, 0.88f, 0.88f, 0.92f)
            )
        )
        val cabL = if (isSuv) 2.25f else 1.72f
        val cabH = (roofY - beltY) * 0.88f
        val cabZ = if (isSuv) -0.45f else -0.18f
        addTaperedBox(0f, beltY + cabH * 0.48f, cabZ, hw * 1.62f, cabH, cabL, 0.82f, 0.76f, 0.12f, 0.18f, 0.26f)
        addEllipsoid(-hw * 0.66f, beltY * 0.74f, halfL - 0.04f, 0.15f, 0.075f, 0.06f, stacks = 3, slices = 6, r = 1.0f, g = 0.94f, b = 0.74f)
        addEllipsoid(hw * 0.66f, beltY * 0.74f, halfL - 0.04f, 0.15f, 0.075f, 0.06f, stacks = 3, slices = 6, r = 1.0f, g = 0.94f, b = 0.74f)
        addEllipsoid(-hw * 0.66f, beltY * 0.80f, -halfL + 0.04f, 0.16f, 0.078f, 0.06f, stacks = 3, slices = 6, r = 1.0f, g = 0.18f, b = 0.20f)
        addEllipsoid(hw * 0.66f, beltY * 0.80f, -halfL + 0.04f, 0.16f, 0.078f, 0.06f, stacks = 3, slices = 6, r = 1.0f, g = 0.18f, b = 0.20f)
    }.build()

    private fun buildTruckMesh() = RashGlMeshBuilder(1400).apply {
        addTaperedBox(0f, 0.66f, 0f, 2.24f, 0.58f, 5.10f, 0.96f, 0.96f, 0.24f, 0.26f, 0.30f)
        addLoftedProfileZ(
            listOf(
                LoftProfileZ(0.84f, 0.86f, 2.12f, 1.06f, 0.98f, 0.90f, 0.90f, 0.94f),
                LoftProfileZ(1.92f, 0.86f, 2.08f, 1.06f, 0.94f, 0.90f, 0.90f, 0.94f),
                LoftProfileZ(2.44f, 0.82f, 1.48f, 0.98f, 0.86f, 0.14f, 0.20f, 0.28f, 0.88f, 0.88f, 0.92f)
            )
        )
        addTaperedBox(0f, 1.76f, -0.82f, 2.28f, 1.78f, 3.25f, 0.98f, 0.99f, 0.84f, 0.86f, 0.88f)
        addEllipsoid(-0.78f, 0.80f, 2.48f, 0.16f, 0.09f, 0.05f, stacks = 3, slices = 6, r = 1.0f, g = 0.94f, b = 0.74f)
        addEllipsoid(0.78f, 0.80f, 2.48f, 0.16f, 0.09f, 0.05f, stacks = 3, slices = 6, r = 1.0f, g = 0.94f, b = 0.74f)
        addEllipsoid(-0.82f, 0.82f, -2.52f, 0.17f, 0.09f, 0.05f, stacks = 3, slices = 6, r = 1.0f, g = 0.18f, b = 0.20f)
        addEllipsoid(0.82f, 0.82f, -2.52f, 0.17f, 0.09f, 0.05f, stacks = 3, slices = 6, r = 1.0f, g = 0.18f, b = 0.20f)
    }.build()

    private fun buildCattleMesh() = RashGlMeshBuilder(1000).apply {
        addEllipsoid(0f, 0.86f, 0f, 0.36f, 0.34f, 0.76f, stacks = 5, slices = 8, r = 0.58f, g = 0.40f, b = 0.26f)
        addEllipsoid(0.24f, 0.96f, 0.10f, 0.16f, 0.18f, 0.28f, stacks = 4, slices = 7, r = 0.92f, g = 0.90f, b = 0.86f)
        addEllipsoid(0.76f, 1.08f, 0f, 0.25f, 0.22f, 0.21f, stacks = 5, slices = 8, r = 0.52f, g = 0.34f, b = 0.22f)
        addCylinderY(0.72f, 1.24f, -0.20f, 0.035f, 0.015f, 0.20f, sides = 6, r = 0.90f, g = 0.86f, b = 0.78f)
        addCylinderY(0.72f, 1.24f, 0.20f, 0.035f, 0.015f, 0.20f, sides = 6, r = 0.90f, g = 0.86f, b = 0.78f)
        for (lx in floatArrayOf(-0.20f, 0.20f)) for (lz in floatArrayOf(-0.48f, 0.48f)) {
            addSculptedCapsuleY(lx, 0.04f, lz, 0.055f, 0.072f, 0.088f, 0.58f, sides = 6, r = 0.46f, g = 0.30f, b = 0.18f)
        }
    }.build()

    private fun buildPedestrianMesh() = RashGlMeshBuilder(1200).apply {
        addSculptedCapsuleY(-0.10f, 0.04f, 0f, 0.062f, 0.078f, 0.086f, 0.74f, sides = 7, r = 0.18f, g = 0.24f, b = 0.42f)
        addSculptedCapsuleY(0.10f, 0.04f, 0f, 0.062f, 0.078f, 0.086f, 0.74f, sides = 7, r = 0.18f, g = 0.24f, b = 0.42f)
        addLoftedRingsY(
            cx = 0f,
            sides = 9,
            rings = listOf(
                LoftRingY(0.76f, 0f, 0.155f, 0.102f, 0.92f, 0.44f, 0.22f),
                LoftRingY(1.04f, 0f, 0.195f, 0.120f, 0.96f, 0.48f, 0.24f),
                LoftRingY(1.30f, 0f, 0.175f, 0.105f, 0.88f, 0.42f, 0.20f),
                LoftRingY(1.36f, 0f, 0.065f, 0.065f, 0.76f, 0.56f, 0.44f)
            )
        )
        addSculptedCapsuleY(-0.22f, 0.82f, 0f, 0.045f, 0.056f, 0.062f, 0.44f, sides = 6, r = 0.88f, g = 0.42f, b = 0.22f)
        addSculptedCapsuleY(0.22f, 0.82f, 0f, 0.045f, 0.056f, 0.062f, 0.44f, sides = 6, r = 0.88f, g = 0.42f, b = 0.22f)
        addEllipsoid(0f, 1.06f, -0.15f, 0.14f, 0.18f, 0.08f, stacks = 4, slices = 7, r = 0.22f, g = 0.26f, b = 0.32f)
        addEllipsoid(0f, 1.48f, 0f, 0.114f, 0.136f, 0.124f, stacks = 5, slices = 9, r = 0.78f, g = 0.58f, b = 0.44f)
        addEllipsoid(0f, 1.54f, -0.01f, 0.118f, 0.082f, 0.128f, stacks = 4, slices = 8, r = 0.14f, g = 0.12f, b = 0.10f)
    }.build()

    private fun buildDogMesh() = RashGlMeshBuilder(700).apply {
        addEllipsoid(0f, 0.44f, 0f, 0.17f, 0.15f, 0.38f, stacks = 5, slices = 7, r = 0.66f, g = 0.46f, b = 0.26f)
        addEllipsoid(0f, 0.60f, 0.40f, 0.12f, 0.12f, 0.16f, stacks = 4, slices = 7, r = 0.58f, g = 0.38f, b = 0.20f)
        for (lx in floatArrayOf(-0.11f, 0.11f)) for (lz in floatArrayOf(-0.24f, 0.24f)) {
            addSculptedCapsuleY(lx, 0.02f, lz, 0.038f, 0.048f, 0.055f, 0.32f, sides = 6, r = 0.58f, g = 0.40f, b = 0.22f)
        }
    }.build()

    private fun buildBarricadeMesh(isCop: Boolean) = RashGlMeshBuilder(700).apply {
        val r = if (isCop) 0.92f else 1.0f
        val g = if (isCop) 0.20f else 0.72f
        val b = if (isCop) 0.24f else 0.08f
        addTaperedBox(0f, 0.85f, 0f, 3.2f, 0.56f, 0.16f, 0.98f, 0.90f, r, g, b)
        addTaperedBox(-0.8f, 0.85f, 0f, 0.65f, 0.57f, 0.17f, 0.98f, 0.90f, 0.96f, 0.96f, 0.96f)
        addTaperedBox(0.8f, 0.85f, 0f, 0.65f, 0.57f, 0.17f, 0.98f, 0.90f, 0.96f, 0.96f, 0.96f)
        addTaperedBox(-1.35f, 0.44f, 0f, 0.16f, 0.88f, 0.45f, 0.82f, 0.76f, 0.24f, 0.26f, 0.30f)
        addTaperedBox(1.35f, 0.44f, 0f, 0.16f, 0.88f, 0.45f, 0.82f, 0.76f, 0.24f, 0.26f, 0.30f)
    }.build()

    private fun buildRampMesh() = RashGlMeshBuilder(500).apply {
        addQuad(-1.4f, 0f, -2.2f, 1.4f, 0f, -2.2f, 1.2f, 1.05f, 0.8f, -1.2f, 1.05f, 0.8f, 0.16f, 0.26f, 0.36f)
        addQuad(-1.2f, 0.98f, 0.72f, 1.2f, 0.98f, 0.72f, 1.2f, 1.10f, 0.82f, -1.2f, 1.10f, 0.82f, 0.29f, 0.89f, 1.0f)
        addTaperedBox(-1.30f, 0.52f, -0.4f, 0.14f, 0.52f, 2.2f, 0.82f, 0.94f, 0.29f, 0.89f, 1.0f)
        addTaperedBox(1.30f, 0.52f, -0.4f, 0.14f, 0.52f, 2.2f, 0.82f, 0.94f, 0.29f, 0.89f, 1.0f)
    }.build()

    private fun buildLandslideMesh() = RashGlMeshBuilder(900).apply {
        addEllipsoid(-0.6f, 0.65f, 0f, 1.1f, 0.85f, 0.9f, stacks = 4, slices = 7, r = 0.48f, g = 0.40f, b = 0.32f)
        addEllipsoid(0.7f, 0.52f, 0.2f, 0.9f, 0.68f, 0.8f, stacks = 4, slices = 7, r = 0.42f, g = 0.35f, b = 0.28f)
        addEllipsoid(0.05f, 0.95f, -0.2f, 0.8f, 0.72f, 0.75f, stacks = 4, slices = 7, r = 0.54f, g = 0.46f, b = 0.36f)
    }.build()
}
