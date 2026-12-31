package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved static 3D mesh buffer: pos(3), normal(3), uv(2), color(3) = 11 floats/vertex.
 */
class GlMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    val vao: Int
    private val vbo: Int

    init {
        val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        vao = vaos[0]
        vbo = vbos[0]

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, buffer, GLES30.GL_STATIC_DRAW)

        val stride = FLOATS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    /**
     * Zero-copy instanced VAO sharing this mesh's static vertex buffer (loc 0..3)
     * plus a dynamic instance buffer (loc 4 = vec4 posScale, loc 5 = float rotY, loc 6 = vec3 tint).
     */
    fun createInstancedVao(instanceVbo: Int): Int {
        val vaos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        val instVao = vaos[0]
        GLES30.glBindVertexArray(instVao)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val stride = FLOATS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        val instStride = InstancedBatch.FLOATS_PER_INSTANCE * 4
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, instStride, 0)
        GLES30.glVertexAttribDivisor(4, 1)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, instStride, 4 * 4)
        GLES30.glVertexAttribDivisor(5, 1)
        GLES30.glEnableVertexAttribArray(6)
        GLES30.glVertexAttribPointer(6, 3, GLES30.GL_FLOAT, false, instStride, 5 * 4)
        GLES30.glVertexAttribDivisor(6, 1)

        GLES30.glBindVertexArray(0)
        return instVao
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 11
    }
}

/**
 * Reusable zero-allocation GPU instancing batch for roadside props (pines, shrubs, barriers).
 * Instance layout: [x, y, z, scale, rotY, tintR, tintG, tintB] = 8 floats/instance.
 */
class InstancedBatch(
    private val mesh: GlMesh,
    private val maxInstances: Int
) {
    private val data = FloatArray(maxInstances * FLOATS_PER_INSTANCE)
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val instanceVbo: Int
    private val instVao: Int
    var count: Int = 0
        private set

    init {
        val vbos = IntArray(1)
        GLES30.glGenBuffers(1, vbos, 0)
        instanceVbo = vbos[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        instVao = mesh.createInstancedVao(instanceVbo)
    }

    fun reset() {
        count = 0
    }

    fun push(x: Float, y: Float, z: Float, scale: Float, rotY: Float, r: Float, g: Float, b: Float) {
        if (count >= maxInstances) return
        val o = count * FLOATS_PER_INSTANCE
        data[o] = x
        data[o + 1] = y
        data[o + 2] = z
        data[o + 3] = scale
        data[o + 4] = rotY
        data[o + 5] = r
        data[o + 6] = g
        data[o + 7] = b
        count++
    }

    fun upload() {
        if (count <= 0) return
        val floatCount = count * FLOATS_PER_INSTANCE
        buffer.clear()
        buffer.put(data, 0, floatCount)
        buffer.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, floatCount * 4, buffer)
    }

    fun drawOnly() {
        if (count <= 0) return
        GLES30.glBindVertexArray(instVao)
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES, 0, mesh.vertexCount, count)
    }

    fun uploadAndDraw() {
        if (count <= 0) return
        upload()
        drawOnly()
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(instVao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(instanceVbo), 0)
    }

    companion object {
        const val FLOATS_PER_INSTANCE = 8
    }
}

/**
 * Dynamic interleaved mesh for the curved 3D highway ribbon & rolling hillside terrain.
 */
class DynamicGlMesh(maxVertices: Int) {
    val vao: Int
    private val vbo: Int
    private val byteBuf: FloatBuffer
    private var vertexCount = 0

    init {
        byteBuf = ByteBuffer.allocateDirect(maxVertices * GlMesh.FLOATS_PER_VERTEX * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        vao = vaos[0]
        vbo = vbos[0]

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, maxVertices * GlMesh.FLOATS_PER_VERTEX * 4, null, GLES30.GL_DYNAMIC_DRAW)

        val stride = GlMesh.FLOATS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)
        GLES30.glBindVertexArray(0)
    }

    fun upload(data: FloatArray, floatCount: Int) {
        vertexCount = floatCount / GlMesh.FLOATS_PER_VERTEX
        byteBuf.clear()
        byteBuf.put(data, 0, floatCount)
        byteBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, floatCount * 4, byteBuf)
    }

    fun draw() {
        if (vertexCount <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
    }
}

/**
 * Modular sculpted 3D vintage boxy sedan part meshes.
 * Facing direction: -Z is forward (away from chase camera), +Z is rear facing camera.
 */
data class SedanMeshSet(
    val bodyPaint: GlMesh,      // Satin lower body + wheel arches + thick A/B/C pillars
    val glass: GlMesh,          // Dark tinted wrap-around windshields + side windows
    val trim: GlMesh,           // Chrome bumpers, side mirrors, grille, plate recess, wheel wells
    val wheel: GlMesh,          // Rotating 3D tire + classic chrome dish hubcap
    val tailLeft: GlMesh,       // Left ruby brake/tail lens
    val tailRight: GlMesh,      // Right ruby brake/tail lens
    val signalLeft: GlMesh,     // Left amber turn signal lens (stacked top rear + front corner)
    val signalRight: GlMesh,    // Right amber turn signal lens (stacked top rear + front corner)
    val headlights: GlMesh,     // Dual vintage front headlight lenses
    val roofPaint: GlMesh? = null, // Optional contrasting ivory-cream two-tone roof cap
    val interior: GlMesh? = null,  // Optional opaque cabin interior (seats, headrests, dash) visible through tinted glass
    val plateQuad: GlMesh? = null, // Optional UV-mapped real license plate mesh ("CAL 009")
    val wheelRadius: Float = VehicleMesh.WHEEL_RADIUS,
    val wheelTrackX: Float = VehicleMesh.WHEEL_TRACK_HALF_X,
    val frontAxleZ: Float = VehicleMesh.FRONT_AXLE_Z,
    val rearAxleZ: Float = VehicleMesh.REAR_AXLE_Z,
    val rearLightZ: Float = 2.14f,
    val rearLightY: Float = 0.78f,
    val rearLightX: Float = 0.54f,
    val signalLightX: Float = 0.79f,
    val shadowW: Float = 2.75f,
    val shadowL: Float = 5.15f
) {
    fun release() {
        bodyPaint.release(); glass.release(); trim.release(); wheel.release()
        tailLeft.release(); tailRight.release(); signalLeft.release(); signalRight.release()
        headlights.release()
        roofPaint?.release()
        interior?.release()
        plateQuad?.release()
    }
}

/**
 * Modular Police Interceptor attachment kit layered cleanly onto a white sculpted sedan:
 * black hood/trunk/door livery, heavy front push-bumper, and dual-pod Red/Blue roof lightbar.
 */
data class PoliceKitMeshSet(
    val darkLivery: GlMesh,
    val pushBumper: GlMesh,
    val lightbarBase: GlMesh,
    val lightbarRed: GlMesh,
    val lightbarBlue: GlMesh
) {
    fun release() {
        darkLivery.release()
        pushBumper.release()
        lightbarBase.release()
        lightbarRed.release()
        lightbarBlue.release()
    }
}

/** Glowing rooftop TAXI medallion + black-and-white checker side trim band. */
data class TaxiKitMeshSet(
    val roofBase: GlMesh,
    val roofBeacon: GlMesh,
    val checkerAccent: GlMesh
) {
    fun release() {
        roofBase.release()
        roofBeacon.release()
        checkerAccent.release()
    }
}

/** Two-tone 3D floating capsule pill powerup (Health Repair / Lose-Police Stealth). */
data class PillMeshSet(
    val upperHalf: GlMesh,
    val lowerHalf: GlMesh,
    val collarCore: GlMesh
) {
    fun release() {
        upperHalf.release()
        lowerHalf.release()
        collarCore.release()
    }
}

class MeshBuilder {
    private val data = ArrayList<Float>(4096)

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float
    ) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
        data.add(r); data.add(g); data.add(b)
    }

    fun tri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        r: Float, g: Float, b: Float,
        u0: Float = 0f, v0: Float = 0f,
        u1: Float = 1f, v1: Float = 0f,
        u2: Float = 0.5f, v2: Float = 1f
    ) {
        val ax = x1 - x0; val ay = y1 - y0; val az = z1 - z0
        val bx = x2 - x0; val by = y2 - y0; val bz = z2 - z0
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        nx /= len; ny /= len; nz /= len
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
        vertex(x1, y1, z1, nx, ny, nz, u1, v1, r, g, b)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
    }

    fun append(other: MeshBuilder) {
        data.addAll(other.data)
    }

    fun smoothQuad(
        x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float,
        x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float,
        x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float,
        x3: Float, y3: Float, z3: Float, nx3: Float, ny3: Float, nz3: Float,
        r: Float, g: Float, b: Float
    ) {
        vertex(x0, y0, z0, nx0, ny0, nz0, 0f, 0f, r, g, b)
        vertex(x1, y1, z1, nx1, ny1, nz1, 1f, 0f, r, g, b)
        vertex(x2, y2, z2, nx2, ny2, nz2, 1f, 1f, r, g, b)
        vertex(x0, y0, z0, nx0, ny0, nz0, 0f, 0f, r, g, b)
        vertex(x2, y2, z2, nx2, ny2, nz2, 1f, 1f, r, g, b)
        vertex(x3, y3, z3, nx3, ny3, nz3, 0f, 1f, r, g, b)
    }

    fun quad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        u0: Float = 0f, v0: Float = 0f,
        u1: Float = 1f, v1: Float = 0f,
        u2: Float = 1f, v2: Float = 1f,
        u3: Float = 0f, v3: Float = 1f
    ) {
        tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b, u0, v0, u1, v1, u2, v2)
        tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b, u0, v0, u2, v2, u3, v3)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z rear
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
        // -Z front
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b)
        // +Y top
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b)
        // -Y bottom
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.72f, g * 0.72f, b * 0.72f)
        // +X right
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.94f, g * 0.94f, b * 0.94f)
        // -X left
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.94f, g * 0.94f, b * 0.94f)
    }

    /**
     * Sculpted tapered prism between a bottom rectangle and an upper rectangle (for car bodies, cabins, hoods).
     */
    fun addTaperedBox(
        bx: Float, bz0: Float, bz1: Float, y0: Float,
        tx: Float, tz0: Float, tz1: Float, y1: Float,
        r: Float, g: Float, b: Float
    ) {
        // +Z rear face
        quad(-bx, y0, bz1, bx, y0, bz1, tx, y1, tz1, -tx, y1, tz1, r, g, b)
        // -Z front face
        quad(bx, y0, bz0, -bx, y0, bz0, -tx, y1, tz0, tx, y1, tz0, r, g, b)
        // +Y top face
        quad(-tx, y1, tz1, tx, y1, tz1, tx, y1, tz0, -tx, y1, tz0, r, g, b)
        // -Y bottom face
        quad(-bx, y0, bz0, bx, y0, bz0, bx, y0, bz1, -bx, y0, bz1, r * 0.7f, g * 0.7f, b * 0.7f)
        // +X right face
        quad(bx, y0, bz1, bx, y0, bz0, tx, y1, tz0, tx, y1, tz1, r * 0.95f, g * 0.95f, b * 0.95f)
        // -X left face
        quad(-bx, y0, bz0, -bx, y0, bz1, -tx, y1, tz1, -tx, y1, tz0, r * 0.95f, g * 0.95f, b * 0.95f)
    }

    fun addCone(cx: Float, y0: Float, cz: Float, rBot: Float, rTop: Float, height: Float, segs: Int, rBotCol: FloatArray, rTopCol: FloatArray) {
        val step = (2.0 * PI / segs).toFloat()
        val y1 = y0 + height
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val am = (a0 + a1) * 0.5f
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val cm = cos(am); val sm = sin(am)
            // Soft Pixar-like sunlit foliage shading (warm sunlit green vs rich cool dark green #1E4D3B, never near-black)
            val sunDot = ((-0.50f * cm - 0.50f * sm) * 0.72f + 0.24f).coerceIn(-1f, 1f)
            val warmMix = (sunDot * 0.5f + 0.5f).coerceIn(0f, 1f)
            val rMul = 0.76f + warmMix * 0.36f
            val gMul = 0.84f + warmMix * 0.32f
            val bMul = 0.86f + (1f - warmMix) * 0.12f + warmMix * 0.14f
            if (rTop <= 0.001f) {
                tri(
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx, y1, cz,
                    rBotCol[0] * rMul, rBotCol[1] * gMul, rBotCol[2] * bMul
                )
            } else {
                val rAvg = (rBotCol[0] + rTopCol[0]) * 0.5f
                val gAvg = (rBotCol[1] + rTopCol[1]) * 0.5f
                val bAvg = (rBotCol[2] + rTopCol[2]) * 0.5f
                quad(
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    rAvg * rMul, gAvg * gMul, bAvg * bMul
                )
            }
            // Rich cool underside foliage shadow cap (-Y outward)
            tri(
                cx, y0, cz,
                cx + c0 * rBot, y0, cz + s0 * rBot,
                cx + c1 * rBot, y0, cz + s1 * rBot,
                rBotCol[0] * 0.78f, rBotCol[1] * 0.84f, rBotCol[2] * 0.86f
            )
        }
    }

    /** Adds a sculpted cylindrical tire along X with rounded tread shoulders, deep brake backing, and recessed 5-spoke silver rim. */
    fun addWheelX(radius: Float, width: Float, segs: Int, tireCol: FloatArray, rimCol: FloatArray) {
        val hw = width * 0.5f
        val treadHw = width * 0.38f
        val shoulderR = radius * 0.94f
        val rimR = radius * 0.60f
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val y0 = sin(a0); val z0 = cos(a0)
            val y1 = sin(a1); val z1 = cos(a1)
            val treadShade = if (i % 2 == 0) 0.78f else 0.90f
            // Center dark rubber tread band
            quad(
                -treadHw, y0 * radius, z0 * radius,
                treadHw, y0 * radius, z0 * radius,
                treadHw, y1 * radius, z1 * radius,
                -treadHw, y1 * radius, z1 * radius,
                tireCol[0] * treadShade, tireCol[1] * treadShade, tireCol[2] * treadShade
            )
            // Rounded outer & inner rubber shoulder bevels
            quad(
                treadHw, y0 * radius, z0 * radius,
                hw, y0 * shoulderR, z0 * shoulderR,
                hw, y1 * shoulderR, z1 * shoulderR,
                treadHw, y1 * radius, z1 * radius,
                tireCol[0] * 1.15f, tireCol[1] * 1.15f, tireCol[2] * 1.18f
            )
            quad(
                -hw, y0 * shoulderR, z0 * shoulderR,
                -treadHw, y0 * radius, z0 * radius,
                -treadHw, y1 * radius, z1 * radius,
                -hw, y1 * shoulderR, z1 * shoulderR,
                tireCol[0] * 1.15f, tireCol[1] * 1.15f, tireCol[2] * 1.18f
            )
            // Sidewalls & clean classic deep-dish vintage chrome hubcaps (no jagged alternating wedges)
            val dishDepth = 0.045f
            for (side in -1..1 step 2) {
                val x = hw * side
                val xRecess = (hw - dishDepth) * side
                if (side > 0) {
                    // +X outward tire sidewall (matte dark rubber)
                    quad(
                        x, y0 * rimR, z0 * rimR,
                        x, y1 * rimR, z1 * rimR,
                        x, y1 * shoulderR, z1 * shoulderR,
                        x, y0 * shoulderR, z0 * shoulderR,
                        tireCol[0] * 1.18f, tireCol[1] * 1.18f, tireCol[2] * 1.24f
                    )
                    // Crisp chrome steel outer rim lip
                    quad(
                        xRecess, y0 * rimR * 0.86f, z0 * rimR * 0.86f,
                        xRecess, y1 * rimR * 0.86f, z1 * rimR * 0.86f,
                        x, y1 * rimR, z1 * rimR,
                        x, y0 * rimR, z0 * rimR,
                        rimCol[0] * 0.94f, rimCol[1] * 0.95f, rimCol[2] * 0.98f
                    )
                    // Subtle dark recessed steel wheel vent ring
                    tri(
                        xRecess + 0.008f, 0f, 0f,
                        xRecess, y1 * rimR * 0.86f, z1 * rimR * 0.86f,
                        xRecess, y0 * rimR * 0.86f, z0 * rimR * 0.86f,
                        0.26f, 0.28f, 0.32f
                    )
                    // Smooth domed vintage chrome center hubcap (+X outward)
                    tri(
                        x + 0.012f, 0f, 0f,
                        xRecess + 0.016f, y1 * rimR * 0.62f, z1 * rimR * 0.62f,
                        xRecess + 0.016f, y0 * rimR * 0.62f, z0 * rimR * 0.62f,
                        rimCol[0], rimCol[1], rimCol[2]
                    )
                } else {
                    // -X outward tire sidewall
                    quad(
                        x, y0 * shoulderR, z0 * shoulderR,
                        x, y1 * shoulderR, z1 * shoulderR,
                        x, y1 * rimR, z1 * rimR,
                        x, y0 * rimR, z0 * rimR,
                        tireCol[0] * 1.18f, tireCol[1] * 1.18f, tireCol[2] * 1.24f
                    )
                    quad(
                        x, y0 * rimR, z0 * rimR,
                        x, y1 * rimR, z1 * rimR,
                        xRecess, y1 * rimR * 0.86f, z1 * rimR * 0.86f,
                        xRecess, y0 * rimR * 0.86f, z0 * rimR * 0.86f,
                        rimCol[0] * 0.94f, rimCol[1] * 0.95f, rimCol[2] * 0.98f
                    )
                    tri(
                        xRecess - 0.008f, 0f, 0f,
                        xRecess, y0 * rimR * 0.86f, z0 * rimR * 0.86f,
                        xRecess, y1 * rimR * 0.86f, z1 * rimR * 0.86f,
                        0.26f, 0.28f, 0.32f
                    )
                    tri(
                        x - 0.012f, 0f, 0f,
                        xRecess - 0.016f, y0 * rimR * 0.62f, z0 * rimR * 0.62f,
                        xRecess - 0.016f, y1 * rimR * 0.62f, z1 * rimR * 0.62f,
                        rimCol[0], rimCol[1], rimCol[2]
                    )
                }
            }
        }
    }

    /**
     * Crease-aware smooth vertex normals (`computeVertexNormals()` equivalent):
     * averages normals of vertices sharing the same spatial position within `creaseDeg`,
     * giving glossy clearcoat paint smooth specular light glides across curved panels while keeping crisp edges.
     */
    fun computeSmoothNormals(creaseDeg: Float = 52f) {
        val stride = GlMesh.FLOATS_PER_VERTEX
        val count = data.size / stride
        if (count <= 0) return
        val minDot = cos(Math.toRadians(creaseDeg.toDouble())).toFloat()

        // Bucket vertices by quantized 1mm position key
        val buckets = HashMap<Long, MutableList<Int>>(count)
        for (i in 0 until count) {
            val base = i * stride
            val qx = kotlin.math.round(data[base] * 500f).toLong()
            val qy = kotlin.math.round(data[base + 1] * 500f).toLong()
            val qz = kotlin.math.round(data[base + 2] * 500f).toLong()
            val key = ((qx and 0x1FFFFFL) shl 42) or ((qy and 0x1FFFFFL) shl 21) or (qz and 0x1FFFFFL)
            buckets.getOrPut(key) { ArrayList(6) }.add(i)
        }

        val outNormals = FloatArray(count * 3)
        for (i in 0 until count) {
            val b = i * stride
            val nx0 = data[b + 3]; val ny0 = data[b + 4]; val nz0 = data[b + 5]
            val qx = kotlin.math.round(data[b] * 500f).toLong()
            val qy = kotlin.math.round(data[b + 1] * 500f).toLong()
            val qz = kotlin.math.round(data[b + 2] * 500f).toLong()
            val key = ((qx and 0x1FFFFFL) shl 42) or ((qy and 0x1FFFFFL) shl 21) or (qz and 0x1FFFFFL)
            val list = buckets[key]
            var sx = nx0; var sy = ny0; var sz = nz0
            if (list != null) {
                for (j in list) {
                    if (j == i) continue
                    val jb = j * stride
                    val nx1 = data[jb + 3]; val ny1 = data[jb + 4]; val nz1 = data[jb + 5]
                    val dot = nx0 * nx1 + ny0 * ny1 + nz0 * nz1
                    if (dot >= minDot) {
                        sx += nx1; sy += ny1; sz += nz1
                    }
                }
            }
            val len = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-6f)
            outNormals[i * 3] = sx / len
            outNormals[i * 3 + 1] = sy / len
            outNormals[i * 3 + 2] = sz / len
        }
        for (i in 0 until count) {
            val b = i * stride
            data[b + 3] = outNormals[i * 3]
            data[b + 4] = outNormals[i * 3 + 1]
            data[b + 5] = outNormals[i * 3 + 2]
        }
    }

    fun build(): GlMesh = GlMesh(data.toFloatArray())
}

object GlMeshFactory {
    /**
     * Builds a sculpted, multi-part vintage boxy sedan (approx 2.02m wide, 4.38m long, 1.44m tall).
     */
    fun buildVintageSedan(): SedanMeshSet = VehicleMesh.buildVintageSedan()
    fun buildSportsCoupe(): SedanMeshSet = VehicleMesh.buildSportsCoupe()
    fun buildMuscleCar(): SedanMeshSet = VehicleMesh.buildMuscleCar()
    fun buildSuv(): SedanMeshSet = VehicleMesh.buildSuv()
    fun buildPickupTruck(): SedanMeshSet = VehicleMesh.buildPickupTruck()
    fun buildCargoVan(): SedanMeshSet = VehicleMesh.buildCargoVan()
    fun buildBoxTruck(): SedanMeshSet = VehicleMesh.buildBoxTruck()

    /** Multi-layered 3D stylized pine tree with 4 staggered organic tiers & softer smoothed foliage normals. */
    fun buildPineTree(): GlMesh {
        val mb = MeshBuilder()
        // Warm cedar trunk
        mb.addCone(0f, 0f, 0f, 0.44f, 0.22f, 2.35f, 10, floatArrayOf(0.34f, 0.22f, 0.14f), floatArrayOf(0.42f, 0.28f, 0.18f))
        // 4 layered rounded cool-emerald spruce/pine canopy tiers (rich #1E4D3B shaded floor)
        mb.addCone(0f, 1.55f, 0f, 2.48f, 1.05f, 1.95f, 12, floatArrayOf(0.18f, 0.42f, 0.30f), floatArrayOf(0.24f, 0.50f, 0.34f))
        mb.addCone(0.06f, 2.95f, -0.04f, 2.02f, 0.80f, 1.90f, 12, floatArrayOf(0.20f, 0.46f, 0.32f), floatArrayOf(0.26f, 0.53f, 0.35f))
        mb.addCone(-0.04f, 4.30f, 0.05f, 1.52f, 0.50f, 1.85f, 12, floatArrayOf(0.22f, 0.50f, 0.33f), floatArrayOf(0.29f, 0.57f, 0.36f))
        mb.addCone(0f, 5.65f, 0f, 0.98f, 0f, 2.15f, 12, floatArrayOf(0.25f, 0.54f, 0.34f), floatArrayOf(0.32f, 0.60f, 0.38f))
        mb.computeSmoothNormals(creaseDeg = 54f)
        return mb.build()
    }

    /** Tall frosted alpine spruce tree with heavy white snow-capped canopy tiers. */
    fun buildSnowPineTree(): GlMesh {
        val mb = MeshBuilder()
        mb.addCone(0f, 0f, 0f, 0.46f, 0.24f, 2.5f, 10, floatArrayOf(0.26f, 0.20f, 0.16f), floatArrayOf(0.32f, 0.25f, 0.20f))
        // Lower dark-evergreen pine boughs topped with thick glacier-white snow shelves
        mb.addCone(0f, 1.6f, 0f, 2.65f, 1.25f, 1.25f, 12, floatArrayOf(0.14f, 0.28f, 0.30f), floatArrayOf(0.20f, 0.36f, 0.38f))
        mb.addCone(0f, 2.55f, 0f, 2.35f, 1.05f, 0.95f, 12, floatArrayOf(0.84f, 0.91f, 0.97f), floatArrayOf(0.96f, 0.98f, 1.00f))
        mb.addCone(0f, 3.25f, 0f, 1.98f, 0.85f, 1.15f, 12, floatArrayOf(0.16f, 0.32f, 0.34f), floatArrayOf(0.22f, 0.40f, 0.42f))
        mb.addCone(0f, 4.10f, 0f, 1.75f, 0.68f, 0.92f, 12, floatArrayOf(0.86f, 0.93f, 0.98f), floatArrayOf(0.98f, 0.99f, 1.00f))
        mb.addCone(0f, 4.78f, 0f, 1.38f, 0.35f, 1.05f, 12, floatArrayOf(0.18f, 0.34f, 0.38f), floatArrayOf(0.24f, 0.44f, 0.48f))
        mb.addCone(0f, 5.55f, 0f, 1.18f, 0f, 2.10f, 12, floatArrayOf(0.88f, 0.94f, 0.99f), floatArrayOf(0.99f, 1.00f, 1.00f))
        mb.computeSmoothNormals(creaseDeg = 55f)
        return mb.build()
    }

    /** Tall curving Tropical Coconut Palm Tree with 7 sweeping frond leaves. */
    fun buildPalmTree(): GlMesh {
        val mb = MeshBuilder()
        val barkA = floatArrayOf(0.46f, 0.33f, 0.21f)
        val barkB = floatArrayOf(0.56f, 0.42f, 0.28f)
        // Gently curved 5-segment leaning trunk
        var cx = 0f
        var cy = 0f
        var r0 = 0.40f
        for (i in 0 until 5) {
            val segH = 1.65f
            val r1 = (r0 - 0.045f).coerceAtLeast(0.18f)
            mb.addCone(cx, cy, 0f, r0, r1, segH, 8, barkA, barkB)
            cx += 0.24f + i * 0.08f
            cy += segH - 0.08f
            r0 = r1
        }
        // Dark coconut cluster at crown base
        mb.addCone(cx, cy - 0.35f, 0f, 0.42f, 0.28f, 0.46f, 8, floatArrayOf(0.30f, 0.20f, 0.12f), floatArrayOf(0.38f, 0.26f, 0.14f))
        // 7 fanning arched palm fronds radiating from crown
        val fronds = 7
        val leafDark = floatArrayOf(0.12f, 0.48f, 0.20f)
        val leafBright = floatArrayOf(0.28f, 0.72f, 0.26f)
        for (f in 0 until fronds) {
            val a = (f.toFloat() / fronds) * (2.0 * PI).toFloat()
            val cosA = cos(a)
            val sinA = sin(a)
            val perpX = -sinA * 0.56f
            val perpZ = cosA * 0.56f
            val midX = cx + cosA * 2.15f
            val midZ = sinA * 2.15f
            val midY = cy + 0.72f
            val tipX = cx + cosA * 4.25f
            val tipZ = sinA * 4.25f
            val tipY = cy - 0.55f
            // Upper inner frond arch (double-sided so visible from all angles)
            mb.tri(cx, cy + 0.18f, 0f, midX + perpX, midY, midZ + perpZ, midX - perpX, midY, midZ - perpZ, leafBright[0], leafBright[1], leafBright[2])
            mb.tri(cx, cy + 0.18f, 0f, midX - perpX, midY, midZ - perpZ, midX + perpX, midY, midZ + perpZ, leafDark[0], leafDark[1], leafDark[2])
            // Drooping outer frond blade
            mb.tri(midX + perpX, midY, midZ + perpZ, tipX, tipY, tipZ, midX - perpX, midY, midZ - perpZ, leafBright[0], leafBright[1], leafBright[2])
            mb.tri(midX - perpX, midY, midZ - perpZ, tipX, tipY, tipZ, midX + perpX, midY, midZ + perpZ, leafDark[0], leafDark[1], leafDark[2])
        }
        mb.computeSmoothNormals(creaseDeg = 60f)
        return mb.build()
    }

    /** Iconic Desert Saguaro Cactus with twin curved side arms. */
    fun buildCactus(): GlMesh {
        val mb = MeshBuilder()
        val cDark = floatArrayOf(0.24f, 0.44f, 0.22f)
        val cLit = floatArrayOf(0.36f, 0.58f, 0.28f)
        // Main ribbed trunk
        mb.addCone(0f, 0f, 0f, 0.46f, 0.40f, 4.8f, 8, cDark, cLit)
        mb.addCone(0f, 4.8f, 0f, 0.40f, 0.08f, 0.42f, 8, cLit, cLit)
        // Left arm curving outward & upward
        mb.addBox(-0.78f, 2.25f, 0f, 0.95f, 0.50f, 0.50f, cDark[0], cDark[1], cDark[2])
        mb.addCone(-1.12f, 2.25f, 0f, 0.28f, 0.25f, 1.95f, 8, cDark, cLit)
        mb.addCone(-1.12f, 4.20f, 0f, 0.25f, 0.06f, 0.28f, 8, cLit, cLit)
        // Right arm (slightly higher)
        mb.addBox(0.76f, 2.85f, 0f, 0.92f, 0.48f, 0.48f, cDark[0], cDark[1], cDark[2])
        mb.addCone(1.08f, 2.85f, 0f, 0.26f, 0.23f, 1.72f, 8, cDark, cLit)
        mb.addCone(1.08f, 4.57f, 0f, 0.23f, 0.06f, 0.24f, 8, cLit, cLit)
        mb.computeSmoothNormals(creaseDeg = 55f)
        return mb.build()
    }

    /** Towering sleek metropolitan glass skyscraper with illuminated window bands & rooftop spire. */
    fun buildSkyscraper(): GlMesh {
        val mb = MeshBuilder()
        val towerBase = floatArrayOf(0.18f, 0.22f, 0.30f)
        val towerTop = floatArrayOf(0.28f, 0.34f, 0.44f)
        val glassBand = floatArrayOf(0.62f, 0.88f, 1.00f)
        val warmBand = floatArrayOf(1.00f, 0.82f, 0.44f)
        // Main stepped high-rise core
        mb.addBox(0f, 11.0f, 0f, 8.2f, 22.0f, 7.6f, towerBase[0], towerBase[1], towerBase[2])
        mb.addBox(0f, 25.5f, 0f, 6.2f, 7.0f, 5.8f, towerTop[0], towerTop[1], towerTop[2])
        mb.addBox(0f, 30.2f, 0f, 3.6f, 2.4f, 3.6f, 0.24f, 0.28f, 0.36f)
        // Rooftop antenna beacon
        mb.addCone(0f, 31.4f, 0f, 0.20f, 0.06f, 3.8f, 6, floatArrayOf(0.75f, 0.80f, 0.88f), floatArrayOf(1.0f, 0.35f, 0.45f))
        // Crisp horizontal illuminated window stripes across all 4 facades
        for (floor in 0..6) {
            val fy = 3.2f + floor * 2.85f
            val col = if (floor % 3 == 0) warmBand else glassBand
            mb.addBox(0f, fy, 0f, 8.38f, 0.72f, 7.78f, col[0], col[1], col[2])
        }
        // Upper setback glowing crown band
        mb.addBox(0f, 27.6f, 0f, 6.38f, 0.85f, 5.98f, glassBand[0], glassBand[1], glassBand[2])
        return mb.build()
    }

    /** Sleek curved cantilevered highway LED streetlamp overhanging the shoulder. */
    fun buildStreetLamp(): GlMesh {
        val mb = MeshBuilder()
        val pole = floatArrayOf(0.42f, 0.46f, 0.52f)
        val glow = floatArrayOf(1.00f, 0.94f, 0.78f)
        // Base flange + tall slender column
        mb.addBox(0f, 0.25f, 0f, 0.55f, 0.50f, 0.55f, 0.32f, 0.36f, 0.40f)
        mb.addCone(0f, 0.5f, 0f, 0.16f, 0.11f, 8.2f, 8, pole, pole)
        // Sweeping cantilevered arm pointing toward +X (mirrored for right side via scale)
        mb.addBox(1.45f, 8.65f, 0f, 3.0f, 0.16f, 0.18f, pole[0], pole[1], pole[2])
        // Luminaire fixture & bright LED head
        mb.addBox(2.75f, 8.55f, 0f, 0.78f, 0.14f, 0.36f, 0.22f, 0.26f, 0.30f)
        mb.addBox(2.75f, 8.44f, 0f, 0.68f, 0.10f, 0.28f, glow[0], glow[1], glow[2])
        return mb.build()
    }

    /** Layered flat-top red-rock desert sandstone mesa / canyon butte. */
    fun buildDesertMesa(): GlMesh {
        val mb = MeshBuilder()
        val rDark = floatArrayOf(0.68f, 0.34f, 0.20f)
        val rMid = floatArrayOf(0.84f, 0.48f, 0.28f)
        val rTop = floatArrayOf(0.92f, 0.62f, 0.38f)
        // Wide talus skirt
        mb.addTaperedBox(6.8f, -6.4f, 6.4f, 0f, 4.9f, -4.6f, 4.6f, 5.2f, rDark[0], rDark[1], rDark[2])
        // Stepped sheer canyon wall
        mb.addTaperedBox(4.6f, -4.2f, 4.2f, 5.2f, 3.9f, -3.7f, 3.7f, 11.4f, rMid[0], rMid[1], rMid[2])
        // Flat sandstone mesa cap
        mb.addTaperedBox(4.2f, -3.9f, 3.9f, 11.4f, 3.6f, -3.4f, 3.4f, 13.0f, rTop[0], rTop[1], rTop[2])
        return mb.build()
    }

    /** Sleek aerodynamic Salt Speedway distance marker pylon with glowing cyan fin. */
    fun buildSpeedPylon(): GlMesh {
        val mb = MeshBuilder()
        mb.addTaperedBox(0.32f, -0.45f, 0.45f, 0f, 0.16f, -0.25f, 0.25f, 4.2f, 0.90f, 0.94f, 0.98f)
        mb.addBox(0f, 3.2f, 0f, 0.42f, 0.95f, 0.56f, 0.14f, 0.86f, 1.00f)
        mb.addBox(0f, 1.4f, 0f, 0.46f, 0.28f, 0.62f, 0.98f, 0.56f, 0.18f)
        return mb.build()
    }

    /** Multi-lobe stylized 3D roadside shrub cluster with smooth sunlit olive/sage canopy shading. */
    fun buildShrub(): GlMesh {
        val mb = MeshBuilder()
        mb.addCone(0f, 0f, 0f, 1.22f, 0.72f, 0.88f, 12, floatArrayOf(0.18f, 0.38f, 0.21f), floatArrayOf(0.27f, 0.48f, 0.26f))
        mb.addCone(0f, 0.82f, 0f, 0.72f, 0f, 0.52f, 12, floatArrayOf(0.24f, 0.46f, 0.25f), floatArrayOf(0.32f, 0.55f, 0.29f))
        mb.addCone(-0.72f, 0f, 0.32f, 0.86f, 0.38f, 0.72f, 10, floatArrayOf(0.16f, 0.36f, 0.20f), floatArrayOf(0.25f, 0.46f, 0.25f))
        mb.addCone(0.68f, 0f, -0.26f, 0.80f, 0.32f, 0.68f, 10, floatArrayOf(0.19f, 0.40f, 0.22f), floatArrayOf(0.28f, 0.50f, 0.27f))
        mb.computeSmoothNormals(creaseDeg = 58f)
        return mb.build()
    }

    /** Authentic 3D weathered concrete Jersey barrier segment (length 6m along Z). */
    fun buildJerseyBarrier(): GlMesh {
        val mb = MeshBuilder()
        val len = 6.0f
        val hz = len * 0.5f
        val cLight = floatArrayOf(0.76f, 0.77f, 0.74f)
        val cMid = floatArrayOf(0.66f, 0.67f, 0.64f)
        // Lower flared concrete foot
        mb.addTaperedBox(0.36f, -hz, hz, 0f, 0.22f, -hz, hz, 0.42f, cMid[0], cMid[1], cMid[2])
        // Upper tapered concrete spine
        mb.addTaperedBox(0.22f, -hz, hz, 0.42f, 0.14f, -hz, hz, 1.05f, cLight[0], cLight[1], cLight[2])
        // Recessed expansion seam cap + amber reflector markers
        mb.addBox(0f, 1.06f, 0f, 0.30f, 0.04f, len * 0.99f, 0.80f, 0.81f, 0.78f)
        mb.addBox(0.19f, 0.88f, -1.8f, 0.03f, 0.09f, 0.22f, 0.95f, 0.70f, 0.14f)
        mb.addBox(-0.19f, 0.88f, -1.8f, 0.03f, 0.09f, 0.22f, 0.95f, 0.70f, 0.14f)
        mb.addBox(0.19f, 0.88f, 1.8f, 0.03f, 0.09f, 0.22f, 0.95f, 0.95f, 0.95f)
        mb.addBox(-0.19f, 0.88f, 1.8f, 0.03f, 0.09f, 0.22f, 0.95f, 0.95f, 0.95f)
        return mb.build()
    }

    /** Realistic 3D overhead steel highway gantry truss (+1.2f higher Y clearance so traffic reads cleanly beneath). */
    fun buildOverheadGantry(): GlMesh {
        val mb = MeshBuilder()
        val sR = 0.62f; val sG = 0.67f; val sB = 0.71f
        val dR = 0.44f; val dG = 0.49f; val dB = 0.54f
        val spanHalf = 10.6f
        val topH = 8.6f

        // Twin heavy steel support legs + concrete bases on both shoulders
        for (sx in floatArrayOf(-spanHalf, spanHalf)) {
            mb.addBox(sx, 0.6f, 0f, 0.95f, 1.2f, 0.95f, 0.66f, 0.68f, 0.66f)
            mb.addBox(sx, topH * 0.5f, -0.35f, 0.34f, topH, 0.34f, sR, sG, sB)
            mb.addBox(sx, topH * 0.5f, 0.35f, 0.34f, topH, 0.34f, dR, dG, dB)
            // Cross rungs up support tower
            for (y in 2..7 step 1) {
                mb.addBox(sx, y.toFloat(), 0f, 0.20f, 0.14f, 0.80f, dR, dG, dB)
            }
        }
        // Horizontal truss upper & lower chords
        val beamLen = spanHalf * 2f + 0.6f
        mb.addBox(0f, topH - 0.1f, -0.35f, beamLen, 0.26f, 0.26f, sR, sG, sB)
        mb.addBox(0f, topH - 0.1f, 0.35f, beamLen, 0.26f, 0.26f, sR, sG, sB)
        mb.addBox(0f, topH - 1.55f, -0.35f, beamLen, 0.26f, 0.26f, dR, dG, dB)
        mb.addBox(0f, topH - 1.55f, 0.35f, beamLen, 0.26f, 0.26f, dR, dG, dB)
        // Diagonal steel truss struts across the span
        var x = -spanHalf + 0.8f
        while (x < spanHalf - 0.6f) {
            mb.addBox(x, topH - 0.82f, -0.35f, 0.14f, 1.48f, 0.14f, dR, dG, dB)
            mb.addBox(x, topH - 0.82f, 0.35f, 0.14f, 1.48f, 0.14f, dR, dG, dB)
            x += 1.8f
        }
        // Backing metal box for the green exit sign mounted over right lanes
        mb.addBox(2.2f, topH - 0.72f, 0.56f, 8.6f, 2.58f, 0.16f, 0.14f, 0.22f, 0.18f)
        return mb.build()
    }

    /** UV-mapped quad for the live green overhead exit sign texture facing the player (+Z). */
    fun buildExitSignPanel(): GlMesh {
        val mb = MeshBuilder()
        val hw = 4.2f
        val hh = 1.24f
        val cy = 8.6f - 0.72f
        val cx = 2.2f
        mb.quad(
            cx - hw, cy - hh, 0.66f,
            cx + hw, cy - hh, 0.66f,
            cx + hw, cy + hh, 0.66f,
            cx - hw, cy + hh, 0.66f,
            1f, 1f, 1f,
            0f, 1f,
            1f, 1f,
            1f, 0f,
            0f, 0f
        )
        return mb.build()
    }

    /** Stylized floating 3D downward indicator arrow hovered above active Petty Blocker car roofs. */
    fun buildBlockerArrow(): GlMesh {
        val mb = MeshBuilder()
        // Inverted pyramid tip pointing down toward the blocker's roof
        mb.addCone(0f, 0.32f, 0f, 0.0f, 0.38f, 0.42f, 4, floatArrayOf(1.0f, 0.30f, 0.14f), floatArrayOf(1.0f, 0.68f, 0.12f))
        // Arrow stem
        mb.addBox(0f, 0.86f, 0f, 0.22f, 0.34f, 0.22f, 1.0f, 0.62f, 0.12f)
        return mb.build()
    }

    /** Flat debris chunk / cube for pooled side-swipe impact shards. */
    fun buildDebrisChunk(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 0.28f, 0.12f, 0.36f, 0.96f, 0.96f, 0.96f)
        return mb.build()
    }

    /** Detaching rubber tire + metallic alloy rim spare part that spins & bounces across asphalt. */
    fun buildSpareTire(): GlMesh {
        val mb = MeshBuilder()
        mb.addWheelX(
            radius = 0.36f,
            width = 0.26f,
            segs = 14,
            tireCol = floatArrayOf(0.09f, 0.10f, 0.12f),
            rimCol = floatArrayOf(0.78f, 0.82f, 0.88f)
        )
        return mb.build()
    }

    /** Bent sheet-metal hood / bonnet panel (white vertex color tinted with wrecked car's paint). */
    fun buildSpareHood(): GlMesh {
        val mb = MeshBuilder()
        // Slightly creased/bent two-wing hood panel + dark stamped underside frame
        mb.addTaperedBox(0.58f, -0.44f, 0.0f, 0.02f, 0.54f, -0.42f, 0.0f, 0.08f, 0.98f, 0.98f, 0.99f)
        mb.addTaperedBox(0.54f, 0.0f, 0.44f, -0.02f, 0.50f, 0.0f, 0.42f, 0.06f, 0.94f, 0.95f, 0.97f)
        mb.addBox(0f, -0.03f, 0f, 0.96f, 0.04f, 0.72f, 0.18f, 0.19f, 0.22f)
        mb.computeSmoothNormals(creaseDeg = 42f)
        return mb.build()
    }

    /** Sculpted side door panel with window beltline frame & chrome handle. */
    fun buildSpareDoor(): GlMesh {
        val mb = MeshBuilder()
        // Painted lower door skin
        mb.addBox(0f, -0.10f, 0f, 0.11f, 0.50f, 0.96f, 0.98f, 0.98f, 0.99f)
        // Upper window frame surround bars
        mb.addBox(0f, 0.30f, -0.44f, 0.07f, 0.34f, 0.08f, 0.22f, 0.24f, 0.28f)
        mb.addBox(0f, 0.30f, 0.44f, 0.07f, 0.34f, 0.08f, 0.22f, 0.24f, 0.28f)
        mb.addBox(0f, 0.46f, 0f, 0.07f, 0.07f, 0.94f, 0.22f, 0.24f, 0.28f)
        // Chrome door handle
        mb.addBox(0.08f, 0.04f, 0.24f, 0.04f, 0.05f, 0.18f, 0.85f, 0.88f, 0.92f)
        mb.computeSmoothNormals(creaseDeg = 45f)
        return mb.build()
    }

    /** Twisted chrome/steel front or rear bumper beam with corner caps. */
    fun buildSpareBumper(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0f, 0f, 1.38f, 0.20f, 0.24f, 0.88f, 0.90f, 0.94f)
        mb.addBox(-0.74f, 0.02f, 0.12f, 0.18f, 0.18f, 0.32f, 0.84f, 0.86f, 0.90f)
        mb.addBox(0.74f, -0.02f, 0.10f, 0.18f, 0.18f, 0.30f, 0.84f, 0.86f, 0.90f)
        mb.computeSmoothNormals(creaseDeg = 48f)
        return mb.build()
    }

    /** Razor-sharp faceted windshield glass shard that glints dramatically in sunlight. */
    fun buildSpareGlass(): GlMesh {
        val mb = MeshBuilder()
        val r = 0.72f; val g = 0.90f; val b = 1.00f
        // Front & back faces of a jagged wedge shard
        mb.tri(-0.26f, -0.10f, 0.02f, 0.28f, -0.04f, 0.02f, 0.04f, 0.24f, 0.02f, r, g, b)
        mb.tri(0.28f, -0.04f, -0.02f, -0.26f, -0.10f, -0.02f, 0.04f, 0.24f, -0.02f, r * 0.88f, g * 0.92f, b)
        mb.tri(-0.26f, -0.10f, 0.02f, 0.04f, 0.24f, 0.02f, -0.18f, 0.12f, -0.02f, r * 0.95f, g * 0.96f, b)
        mb.computeSmoothNormals(creaseDeg = 35f)
        return mb.build()
    }

    /** Low-poly stylized volumetric puff sphere for pooled smoke/fire particles. */
    fun buildPuffSphere(): GlMesh {
        val mb = MeshBuilder()
        val stacks = 6
        val slices = 8
        for (i in 0 until stacks) {
            val phi0 = (PI * i / stacks).toFloat()
            val phi1 = (PI * (i + 1) / stacks).toFloat()
            val y0 = cos(phi0); val r0 = sin(phi0)
            val y1 = cos(phi1); val r1 = sin(phi1)
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val x00 = cos(th0) * r0; val z00 = sin(th0) * r0
                val x01 = cos(th1) * r0; val z01 = sin(th1) * r0
                val x10 = cos(th0) * r1; val z10 = sin(th0) * r1
                val x11 = cos(th1) * r1; val z11 = sin(th1) * r1
                mb.quad(x00, y0, z00, x01, y0, z01, x11, y1, z11, x10, y1, z10, 1f, 1f, 1f)
            }
        }
        return mb.build()
    }

    /** Full-span checkered Start/Finish overhead circuit archway (21.2m wide, 8.6m high). */
    fun buildStartFinishArch(): GlMesh {
        val mb = MeshBuilder()
        val spanHalf = 10.6f
        val topH = 8.6f
        val darkR = 0.14f; val darkG = 0.16f; val darkB = 0.22f
        val goldR = 0.96f; val goldG = 0.76f; val goldB = 0.18f

        for (sx in floatArrayOf(-spanHalf, spanHalf)) {
            mb.addBox(sx, 0.7f, 0f, 1.1f, 1.4f, 1.1f, 0.68f, 0.70f, 0.72f)
            // Alternating black/white checkered column blocks
            for (tier in 0..5) {
                val isWhite = tier % 2 == 0
                val cr = if (isWhite) 0.94f else darkR
                val cg = if (isWhite) 0.96f else darkG
                val cb = if (isWhite) 0.98f else darkB
                mb.addBox(sx, 1.85f + tier * 1.1f, 0f, 0.66f, 1.08f, 0.66f, cr, cg, cb)
            }
        }
        // Overhead arch truss + gold trim caps + backing housing for banner
        val beamLen = spanHalf * 2f + 1.2f
        mb.addBox(0f, topH - 0.15f, 0f, beamLen, 0.34f, 0.95f, goldR, goldG, goldB)
        mb.addBox(0f, topH - 1.95f, 0f, beamLen, 0.26f, 0.90f, darkR, darkG, darkB)
        mb.addBox(0f, topH - 1.05f, 0.36f, 13.8f, 2.25f, 0.22f, darkR, darkG, darkB)
        return mb.build()
    }

    /** UV-mapped full-span Start/Finish checkered banner quad facing player (+Z). */
    fun buildFinishBannerPanel(): GlMesh {
        val mb = MeshBuilder()
        val hw = 6.7f
        val hh = 1.05f
        val cy = 8.6f - 1.05f
        mb.quad(
            -hw, cy - hh, 0.50f,
            hw, cy - hh, 0.50f,
            hw, cy + hh, 0.50f,
            -hw, cy + hh, 0.50f,
            1f, 1f, 1f,
            0f, 1f,
            1f, 1f,
            1f, 0f,
            0f, 0f
        )
        return mb.build()
    }

    /** Glowing cyan 3D Nitro Canister pickup with silver valve cap and crisp collar rings. */
    fun buildNitroCanister(): GlMesh {
        val mb = MeshBuilder()
        // Outer glowing cyan tank body
        mb.addCone(0f, 0.0f, 0f, 0.38f, 0.38f, 1.05f, 12, floatArrayOf(0.06f, 0.78f, 1.0f), floatArrayOf(0.18f, 0.92f, 1.0f))
        // Tapered rounded shoulder & base cap
        mb.addCone(0f, 1.05f, 0f, 0.38f, 0.16f, 0.24f, 12, floatArrayOf(0.18f, 0.92f, 1.0f), floatArrayOf(0.84f, 0.96f, 1.0f))
        // Chrome pressure valve nozzle
        mb.addCone(0f, 1.29f, 0f, 0.12f, 0.12f, 0.18f, 10, floatArrayOf(0.86f, 0.90f, 0.95f), floatArrayOf(0.95f, 0.98f, 1.0f))
        // High-contrast racing collar bands
        mb.addCone(0f, 0.34f, 0f, 0.405f, 0.405f, 0.12f, 12, floatArrayOf(0.96f, 0.99f, 1.0f), floatArrayOf(0.96f, 0.99f, 1.0f))
        mb.addCone(0f, 0.72f, 0f, 0.405f, 0.405f, 0.12f, 12, floatArrayOf(0.96f, 0.99f, 1.0f), floatArrayOf(0.96f, 0.99f, 1.0f))
        mb.computeSmoothNormals(creaseDeg = 55f)
        return mb.build()
    }

    /** Pointed blue-white 3D exhaust afterburner flame cone pointing toward +Z rear camera. */
    fun buildExhaustFlameCone(): GlMesh {
        val mb = MeshBuilder()
        val segs = 10
        val step = (2.0 * PI / segs).toFloat()
        val baseR = 0.125f
        val len = 0.95f
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val x0 = cos(a0) * baseR; val y0 = sin(a0) * baseR
            val x1 = cos(a1) * baseR; val y1 = sin(a1) * baseR
            mb.tri(x0, y0, 0f, x1, y1, 0f, 0f, 0f, len, 0.32f, 0.86f, 1.0f)
        }
        return mb.build()
    }

    /** Crisp Black-and-White Police Interceptor hood/trunk livery + front push-bumper + Red/Blue roof lightbar. */
    fun buildPoliceInterceptorKit(): PoliceKitMeshSet {
        val livery = MeshBuilder()
        val bumper = MeshBuilder()
        val barBase = MeshBuilder()
        val redPod = MeshBuilder()
        val bluePod = MeshBuilder()

        // Crisp glossy black front hood & rear decklid panels hugging smoothly above white sedan body
        livery.addTaperedBox(0.76f, -2.02f, -0.92f, 0.92f, 0.68f, -1.96f, -0.92f, 1.02f, 0.08f, 0.09f, 0.12f)
        livery.addTaperedBox(0.76f, 1.44f, 2.02f, 0.96f, 0.68f, 1.44f, 1.98f, 1.09f, 0.08f, 0.09f, 0.12f)
        // Side black cruiser lower flank plates
        for (sx in floatArrayOf(-1f, 1f)) {
            livery.addBox(sx * 1.02f, 0.62f, 0.18f, 0.06f, 0.44f, 2.24f, 0.08f, 0.09f, 0.12f)
        }

        // Heavy steel police PIT push-bumper at front nose (-2.24m)
        bumper.addBox(0f, 0.58f, -2.26f, 1.42f, 0.16f, 0.14f, 0.12f, 0.13f, 0.16f)
        bumper.addBox(-0.46f, 0.72f, -2.25f, 0.10f, 0.42f, 0.16f, 0.14f, 0.15f, 0.18f)
        bumper.addBox(0.46f, 0.72f, -2.25f, 0.10f, 0.42f, 0.16f, 0.14f, 0.15f, 0.18f)
        bumper.addBox(0f, 0.84f, -2.26f, 1.02f, 0.08f, 0.10f, 0.16f, 0.17f, 0.20f)

        // Roof lightbar chrome mount & white center module
        barBase.addBox(0f, 1.50f, 0.06f, 1.18f, 0.07f, 0.26f, 0.18f, 0.20f, 0.24f)
        barBase.addBox(0f, 1.57f, 0.06f, 0.22f, 0.11f, 0.24f, 0.92f, 0.95f, 0.98f)

        // Left RED & Right BLUE emergency lightbar lenses
        redPod.addBox(-0.36f, 1.57f, 0.06f, 0.48f, 0.12f, 0.25f, 0.98f, 0.12f, 0.14f)
        bluePod.addBox(0.36f, 1.57f, 0.06f, 0.48f, 0.12f, 0.25f, 0.12f, 0.56f, 1.0f)

        return PoliceKitMeshSet(
            darkLivery = livery.build(),
            pushBumper = bumper.build(),
            lightbarBase = barBase.build(),
            lightbarRed = redPod.build(),
            lightbarBlue = bluePod.build()
        )
    }

    /** Taxi rooftop illuminated cab medallion & checkered flank trim. */
    fun buildTaxiKit(): TaxiKitMeshSet {
        val base = MeshBuilder()
        val beacon = MeshBuilder()
        val checker = MeshBuilder()

        // Roof mount pedestal & warm amber-white illuminated TAXI sign
        base.addBox(0f, 1.50f, 0.04f, 0.66f, 0.06f, 0.24f, 0.14f, 0.15f, 0.18f)
        beacon.addBox(0f, 1.60f, 0.04f, 0.56f, 0.15f, 0.18f, 1.0f, 0.88f, 0.34f)
        // Side checker dashes along door belt
        for (sx in floatArrayOf(-1f, 1f)) {
            for (k in -2..2) {
                val zOff = 0.05f + k * 0.36f
                val isDark = (k and 1) == 0
                val col = if (isDark) 0.10f else 0.96f
                checker.addBox(sx * 1.045f, 0.72f, zOff, 0.025f, 0.09f, 0.17f, col, col, if (isDark) 0.12f else 0.96f)
            }
        }
        return TaxiKitMeshSet(
            roofBase = base.build(),
            roofBeacon = beacon.build(),
            checkerAccent = checker.build()
        )
    }

    /**
     * Sculpted glowing two-tone 3D Capsule Pill pickup (Health Repair & Lose-Police Stealth).
     * Centered around y = 0.75m so it floats cleanly above the highway asphalt.
     */
    fun buildPowerupPill(): PillMeshSet {
        val upper = MeshBuilder()
        val lower = MeshBuilder()
        val collar = MeshBuilder()
        val r = 0.38f

        // Lower capsule dome & lower cylinder half (y = 0.18..0.75)
        lower.addCone(0f, 0.18f, 0f, 0.12f, r, 0.22f, 14, floatArrayOf(0.92f, 0.95f, 0.98f), floatArrayOf(0.98f, 0.99f, 1.0f))
        lower.addCone(0f, 0.40f, 0f, r, r, 0.35f, 14, floatArrayOf(0.95f, 0.97f, 1.0f), floatArrayOf(0.98f, 0.99f, 1.0f))

        // Upper capsule half & rounded dome cap (y = 0.75..1.32)
        upper.addCone(0f, 0.75f, 0f, r, r, 0.35f, 14, floatArrayOf(0.96f, 0.98f, 1.0f), floatArrayOf(1.0f, 1.0f, 1.0f))
        upper.addCone(0f, 1.10f, 0f, r, 0.12f, 0.22f, 14, floatArrayOf(0.98f, 0.99f, 1.0f), floatArrayOf(0.92f, 0.96f, 1.0f))

        // Center glowing emissive seam band + floating orbital energy halo ring
        collar.addCone(0f, 0.69f, 0f, r + 0.045f, r + 0.045f, 0.12f, 16, floatArrayOf(1f, 1f, 1f), floatArrayOf(1f, 1f, 1f))
        collar.addBox(0f, 0.75f, 0f, 1.02f, 0.07f, 0.14f, 1f, 1f, 1f)
        collar.addBox(0f, 0.75f, 0f, 0.14f, 0.07f, 1.02f, 1f, 1f, 1f)

        lower.computeSmoothNormals(creaseDeg = 60f)
        upper.computeSmoothNormals(creaseDeg = 60f)
        collar.computeSmoothNormals(creaseDeg = 55f)
        return PillMeshSet(
            upperHalf = upper.build(),
            lowerHalf = lower.build(),
            collarCore = collar.build()
        )
    }

    /**
     * Layered dusk mountain ridge silhouette ring (~255m radius) encircling the highway valley
     * in dusty sunset violet/indigo so the horizon dissolves into cinematic coastal depth.
     */
    fun buildHorizonRidges(): GlMesh {
        val mb = MeshBuilder()
        val segs = 56
        val radius = 250f
        val baseY = -12f
        val step = (2.0 * PI / segs).toFloat()

        // Outer taller mountain band (cool dusty violet)
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val h0 = 26f + 18f * kotlin.math.abs(sin(a0 * 3.0f + 0.5f)) + 10f * sin(a0 * 7.0f - 0.8f)
            val h1 = 26f + 18f * kotlin.math.abs(sin(a1 * 3.0f + 0.5f)) + 10f * sin(a1 * 7.0f - 0.8f)
            // Dip gracefully straight ahead (-Z) around a = -PI/2 so the burning sunset vista opens up
            val valley0 = 1f - 0.52f * kotlin.math.max(0f, -sin(a0)) * kotlin.math.max(0f, -sin(a0))
            val valley1 = 1f - 0.52f * kotlin.math.max(0f, -sin(a1)) * kotlin.math.max(0f, -sin(a1))
            val y0 = h0 * valley0
            val y1 = h1 * valley1
            val x0 = cos(a0) * radius
            val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius
            val z1 = sin(a1) * radius
            // Face inward toward the camera at origin
            mb.quad(
                x0, baseY, z0,
                x1, baseY, z1,
                x1, y1, z1,
                x0, y0, z0,
                0.80f, 0.80f, 0.82f
            )
        }

        // Closer foothills silhouette (warmer dusky plum-rose)
        val innerR = 205f
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val h0 = 11f + 9f * kotlin.math.abs(cos(a0 * 5.0f + 1.1f)) + 4.5f * sin(a0 * 11.0f)
            val h1 = 11f + 9f * kotlin.math.abs(cos(a1 * 5.0f + 1.1f)) + 4.5f * sin(a1 * 11.0f)
            val valley0 = 1f - 0.62f * kotlin.math.max(0f, -sin(a0)) * kotlin.math.max(0f, -sin(a0))
            val valley1 = 1f - 0.62f * kotlin.math.max(0f, -sin(a1)) * kotlin.math.max(0f, -sin(a1))
            val x0 = cos(a0) * innerR
            val z0 = sin(a0) * innerR
            val x1 = cos(a1) * innerR
            val z1 = sin(a1) * innerR
            mb.quad(
                x0, baseY, z0,
                x1, baseY, z1,
                x1, h1 * valley1, z1,
                x0, h0 * valley0, z0,
                0.60f, 0.60f, 0.62f
            )
        }

        mb.computeSmoothNormals(creaseDeg = 60f)
        return mb.build()
    }

    /**
     * Sleek twin-pylon carbon GT rear spoiler wing for sports coupes, muscle widebodies & hypercars.
     */
    fun buildGtWing(): GlMesh {
        val mb = MeshBuilder()
        val wingY = 1.12f
        val wingZ = 1.88f
        val span = 1.66f
        // Main swept airfoil blade
        mb.addBox(0f, wingY, wingZ, span, 0.045f, 0.28f, 0.14f, 0.16f, 0.20f)
        // Aggressive left & right endplates
        mb.addBox(-span * 0.5f, wingY + 0.01f, wingZ + 0.02f, 0.03f, 0.18f, 0.34f, 0.18f, 0.20f, 0.25f)
        mb.addBox(span * 0.5f, wingY + 0.01f, wingZ + 0.02f, 0.03f, 0.18f, 0.34f, 0.18f, 0.20f, 0.25f)
        // Twin swan-neck uprights anchored to rear deck
        mb.addBox(-0.42f, wingY - 0.16f, wingZ - 0.06f, 0.045f, 0.30f, 0.14f, 0.12f, 0.14f, 0.18f)
        mb.addBox(0.42f, wingY - 0.16f, wingZ - 0.06f, 0.045f, 0.30f, 0.14f, 0.12f, 0.14f, 0.18f)
        mb.computeSmoothNormals(creaseDeg = 35f)
        return mb.build()
    }

    /** Roadside yellow/black sharp-turn reflector chevron sign on twin steel posts facing oncoming traffic (+Z). */
    fun buildChevronSign(): GlMesh {
        val mb = MeshBuilder()
        // Steel post
        mb.addBox(0f, 1.05f, 0f, 0.14f, 2.1f, 0.14f, 0.52f, 0.56f, 0.62f)
        // High-contrast bright amber/yellow sign backing board
        mb.addBox(0f, 2.05f, 0.06f, 1.55f, 1.15f, 0.10f, 0.99f, 0.78f, 0.08f)
        // Bold dark chevron bars pointing RIGHT (+X); renderer rotates 180 or mirrors scaleX for LEFT bends
        mb.addBox(-0.18f, 2.30f, 0.13f, 0.58f, 0.18f, 0.04f, 0.10f, 0.11f, 0.14f)
        mb.addBox(0.18f, 2.05f, 0.13f, 0.34f, 0.44f, 0.04f, 0.10f, 0.11f, 0.14f)
        mb.addBox(-0.18f, 1.80f, 0.13f, 0.58f, 0.18f, 0.04f, 0.10f, 0.11f, 0.14f)
        mb.computeSmoothNormals(creaseDeg = 25f)
        return mb.build()
    }

    /** Sloped stunt launch wedge ramp with cyan glowing side rails. */
    fun buildStuntRamp(): GlMesh {
        val mb = MeshBuilder()
        val hw = 1.45f
        val zFront = -2.2f // high launch lip
        val zBack = 2.2f   // ground entry edge
        val hTop = 1.08f
        // Top angled ramp deck
        mb.quad(-hw, 0.04f, zBack, hw, 0.04f, zBack, hw, hTop, zFront, -hw, hTop, zFront, 0.24f, 0.30f, 0.38f)
        // Back vertical launch drop wall
        mb.quad(hw, 0f, zFront, -hw, 0f, zFront, -hw, hTop, zFront, hw, hTop, zFront, 0.12f, 0.16f, 0.22f)
        // Left & right solid triangular cheeks (outward CCW normals)
        mb.tri(-hw, 0f, zFront, -hw, 0.04f, zBack, -hw, hTop, zFront, 0.18f, 0.22f, 0.28f)
        mb.tri(hw, 0f, zFront, hw, hTop, zFront, hw, 0.04f, zBack, 0.18f, 0.22f, 0.28f)
        // Bottom closure face (-Y outward)
        mb.quad(-hw, 0f, zFront, hw, 0f, zFront, hw, 0f, zBack, -hw, 0f, zBack, 0.10f, 0.12f, 0.16f)
        // Bright cyan top launch rail bar
        mb.addBox(0f, hTop + 0.03f, zFront + 0.08f, hw * 2.04f, 0.09f, 0.20f, 0.22f, 0.92f, 1.0f)
        mb.addBox(-hw + 0.08f, 0.56f, 0f, 0.12f, 0.10f, 4.4f, 0.18f, 0.85f, 1.0f)
        mb.addBox(hw - 0.08f, 0.56f, 0f, 0.12f, 0.10f, 4.4f, 0.18f, 0.85f, 1.0f)
        mb.computeSmoothNormals(creaseDeg = 30f)
        return mb.build()
    }

    /** Striped orange/white roadwork barricade sawhorse with top beacon housing. */
    fun buildHazardBarricade(): GlMesh {
        val mb = MeshBuilder()
        // Twin legs
        mb.addBox(-1.12f, 0.52f, 0f, 0.14f, 1.04f, 0.56f, 0.22f, 0.24f, 0.28f)
        mb.addBox(1.12f, 0.52f, 0f, 0.14f, 1.04f, 0.56f, 0.22f, 0.24f, 0.28f)
        // Top & mid striped beams (orange & bright white)
        mb.addBox(-0.92f, 0.92f, 0f, 0.62f, 0.30f, 0.18f, 0.98f, 0.42f, 0.08f)
        mb.addBox(-0.30f, 0.92f, 0f, 0.62f, 0.30f, 0.18f, 0.98f, 0.98f, 0.98f)
        mb.addBox(0.32f, 0.92f, 0f, 0.62f, 0.30f, 0.18f, 0.98f, 0.42f, 0.08f)
        mb.addBox(0.94f, 0.92f, 0f, 0.62f, 0.30f, 0.18f, 0.98f, 0.98f, 0.98f)
        mb.addBox(0f, 0.46f, 0f, 2.48f, 0.20f, 0.14f, 0.98f, 0.46f, 0.10f)
        // Top amber beacon lamps
        mb.addBox(-0.96f, 1.22f, 0f, 0.22f, 0.24f, 0.22f, 1.0f, 0.72f, 0.10f)
        mb.addBox(0.96f, 1.22f, 0f, 0.22f, 0.24f, 0.22f, 1.0f, 0.72f, 0.10f)
        mb.computeSmoothNormals(creaseDeg = 30f)
        return mb.build()
    }

    /** Bold red/white concrete Jersey chicane block forcing crisp Z-slalom weaves. */
    fun buildChicaneBlock(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.22f, 0f, 3.2f, 0.44f, 0.92f, 0.80f, 0.82f, 0.85f)
        mb.addBox(-1.05f, 0.76f, 0f, 1.05f, 0.68f, 0.62f, 0.95f, 0.18f, 0.20f)
        mb.addBox(0f, 0.76f, 0f, 1.05f, 0.68f, 0.62f, 0.98f, 0.98f, 0.98f)
        mb.addBox(1.05f, 0.76f, 0f, 1.05f, 0.68f, 0.62f, 0.95f, 0.18f, 0.20f)
        mb.addBox(0f, 1.18f, 0f, 3.0f, 0.14f, 0.46f, 0.99f, 0.82f, 0.12f)
        mb.computeSmoothNormals(creaseDeg = 35f)
        return mb.build()
    }

    /** Faceted rock cluster for landslide impediments. */
    fun buildBoulderCluster(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.56f, 0f, 1.85f, 1.12f, 1.45f, 0.54f, 0.46f, 0.38f)
        mb.addBox(-0.88f, 0.38f, 0.36f, 1.05f, 0.76f, 0.98f, 0.48f, 0.42f, 0.34f)
        mb.addBox(0.92f, 0.42f, -0.25f, 1.15f, 0.84f, 1.05f, 0.58f, 0.49f, 0.40f)
        mb.addBox(0.18f, 1.02f, -0.10f, 1.08f, 0.56f, 0.90f, 0.62f, 0.54f, 0.44f)
        mb.computeSmoothNormals(creaseDeg = 60f)
        return mb.build()
    }

    /** Low metallic tire-shredding spike strip with red end caps. */
    fun buildSpikeStrip(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.08f, 0f, 3.6f, 0.16f, 0.52f, 0.16f, 0.18f, 0.22f)
        mb.addBox(-1.72f, 0.14f, 0f, 0.32f, 0.26f, 0.62f, 0.98f, 0.18f, 0.24f)
        mb.addBox(1.72f, 0.14f, 0f, 0.32f, 0.26f, 0.62f, 0.98f, 0.18f, 0.24f)
        for (i in -6..6) {
            mb.addBox(i * 0.24f, 0.22f, 0f, 0.06f, 0.20f, 0.08f, 0.88f, 0.92f, 0.96f)
        }
        mb.computeSmoothNormals(creaseDeg = 20f)
        return mb.build()
    }

    /** Yellow/black rounded highway speed breaker strip. */
    fun buildSpeedBreaker(): GlMesh {
        val mb = MeshBuilder()
        for (i in -4..4) {
            val isYellow = (i % 2) == 0
            val r = if (isYellow) 0.99f else 0.12f
            val g = if (isYellow) 0.80f else 0.13f
            val b = if (isYellow) 0.10f else 0.16f
            mb.addBox(i * 1.45f, 0.09f, 0f, 1.42f, 0.18f, 0.88f, r, g, b)
        }
        mb.computeSmoothNormals(creaseDeg = 40f)
        return mb.build()
    }

    /** Flat road-hugging decal quad for oil slicks, water puddles, and potholes. */
    fun buildFlatRoadDecal(): GlMesh {
        val mb = MeshBuilder()
        mb.quad(-1.5f, 0.04f, 1.8f, 1.5f, 0.04f, 1.8f, 1.5f, 0.04f, -1.8f, -1.5f, 0.04f, -1.8f, 1f, 1f, 1f)
        mb.computeSmoothNormals(creaseDeg = 60f)
        return mb.build()
    }

    /** High-visibility amber/black crossing hazard prop for cattle, dogs & pedestrians. */
    fun buildCrossingProp(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.42f, 0f, 0.56f, 0.62f, 0.96f, 0.94f, 0.62f, 0.18f)
        mb.addBox(0f, 0.86f, -0.36f, 0.44f, 0.38f, 0.44f, 0.98f, 0.82f, 0.54f)
        mb.addBox(-0.18f, 0.16f, -0.28f, 0.12f, 0.32f, 0.12f, 0.28f, 0.22f, 0.18f)
        mb.addBox(0.18f, 0.16f, -0.28f, 0.12f, 0.32f, 0.12f, 0.28f, 0.22f, 0.18f)
        mb.addBox(-0.18f, 0.16f, 0.28f, 0.12f, 0.32f, 0.12f, 0.28f, 0.22f, 0.18f)
        mb.addBox(0.18f, 0.16f, 0.28f, 0.12f, 0.32f, 0.12f, 0.28f, 0.22f, 0.18f)
        mb.computeSmoothNormals(creaseDeg = 45f)
        return mb.build()
    }

    /** Glowing yellow/black crash-cushion nose placed at Y-junction median split mouths. */
    fun buildForkGoreIsland(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.46f, 0f, 1.35f, 0.92f, 1.85f, 0.99f, 0.78f, 0.10f)
        mb.addBox(0f, 0.52f, 0.98f, 1.05f, 0.72f, 0.32f, 0.12f, 0.13f, 0.16f)
        mb.addBox(0f, 1.05f, 0.25f, 0.88f, 0.22f, 0.88f, 0.98f, 0.98f, 0.98f)
        mb.computeSmoothNormals(creaseDeg = 30f)
        return mb.build()
    }

    /** Crisp white roadside highway delineator bollard post with matte black cap. */
    fun buildDelineatorPost(): GlMesh {
        val mb = MeshBuilder()
        mb.addBox(0f, 0.44f, 0f, 0.12f, 0.88f, 0.09f, 0.94f, 0.94f, 0.91f)
        mb.addBox(0f, 0.74f, 0f, 0.13f, 0.14f, 0.10f, 0.11f, 0.13f, 0.16f)
        mb.computeSmoothNormals(creaseDeg = 28f)
        return mb.build()
    }

    /** Sparse 3-blade stylized pastel sage-olive grass tuft matching miniature diorama hills. */
    fun buildGrassTuft(): GlMesh {
        val mb = MeshBuilder()
        val g1 = floatArrayOf(0.42f, 0.50f, 0.27f)
        val g2 = floatArrayOf(0.48f, 0.56f, 0.31f)
        mb.addCone(-0.14f, 0f, 0.05f, 0.09f, 0.01f, 0.46f, 4, g1, g2)
        mb.addCone(0.12f, 0f, -0.06f, 0.10f, 0.01f, 0.54f, 4, g1, g2)
        mb.addCone(0.02f, 0f, 0.12f, 0.08f, 0.01f, 0.38f, 4, g1, g2)
        mb.computeSmoothNormals(creaseDeg = 50f)
        return mb.build()
    }
}
