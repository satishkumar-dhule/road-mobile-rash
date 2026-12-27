package com.satishkumardhule.apexrash.ui.rash.scene3d

import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight, zero-dependency procedural 3D mesh builder for OpenGL ES 2.0.
 * Interleaved vertex layout (10 floats per vertex = 40 bytes):
 *   position (x, y, z) + normal (nx, ny, nz) + color (r, g, b, a)
 */
internal class RashMeshBuilder(initialFloats: Int = 16384) {
    private var data = FloatArray(initialFloats)
    var floatCount: Int = 0
        private set

    val vertexCount: Int get() = floatCount / FLOATS_PER_VERTEX

    private fun ensure(extra: Int) {
        val needed = floatCount + extra
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        ensure(FLOATS_PER_VERTEX)
        var i = floatCount
        data[i++] = x; data[i++] = y; data[i++] = z
        data[i++] = nx; data[i++] = ny; data[i++] = nz
        data[i++] = r; data[i++] = g; data[i++] = b; data[i++] = a
        floatCount = i
    }

    fun pushTri(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        pushVertex(ax, ay, az, nx, ny, nz, r, g, b, a)
        pushVertex(bx, by, bz, nx, ny, nz, r, g, b, a)
        pushVertex(cx, cy, cz, nx, ny, nz, r, g, b, a)
    }

    fun pushTransformed(
        matrix: FloatArray,
        normalMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val tx = matrix[0] * x + matrix[4] * y + matrix[8] * z + matrix[12]
        val ty = matrix[1] * x + matrix[5] * y + matrix[9] * z + matrix[13]
        val tz = matrix[2] * x + matrix[6] * y + matrix[10] * z + matrix[14]
        var tnx = normalMatrix[0] * nx + normalMatrix[4] * ny + normalMatrix[8] * nz
        var tny = normalMatrix[1] * nx + normalMatrix[5] * ny + normalMatrix[9] * nz
        var tnz = normalMatrix[2] * nx + normalMatrix[6] * ny + normalMatrix[10] * nz
        val len = sqrt(tnx * tnx + tny * tny + tnz * tnz).coerceAtLeast(1e-5f)
        tnx /= len; tny /= len; tnz /= len
        pushVertex(tx, ty, tz, tnx, tny, tnz, r, g, b, a)
    }

    private fun makeMatrix(
        tx: Float, ty: Float, tz: Float,
        rx: Float, ry: Float, rz: Float
    ): Pair<FloatArray, FloatArray> {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, tx, ty, tz)
        if (ry != 0f) Matrix.rotateM(m, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(m, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(m, 0, rz, 0f, 0f, 1f)
        val inv = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        val nm = FloatArray(16)
        Matrix.transposeM(nm, 0, inv, 0)
        return m to nm
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Color,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        parent: FloatArray? = null
    ) {
        val (local, _) = makeMatrix(cx, cy, cz, rx, ry, rz)
        val m = FloatArray(16)
        if (parent != null) Matrix.multiplyMM(m, 0, parent, 0, local, 0) else System.arraycopy(local, 0, m, 0, 16)
        val inv = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        val nm = FloatArray(16)
        Matrix.transposeM(nm, 0, inv, 0)

        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val r = color.red; val g = color.green; val b = color.blue; val a = color.alpha

        fun face(
            v0x: Float, v0y: Float, v0z: Float,
            v1x: Float, v1y: Float, v1z: Float,
            v2x: Float, v2y: Float, v2z: Float,
            v3x: Float, v3y: Float, v3z: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            pushTransformed(m, nm, v0x, v0y, v0z, nx, ny, nz, r, g, b, a)
            pushTransformed(m, nm, v1x, v1y, v1z, nx, ny, nz, r, g, b, a)
            pushTransformed(m, nm, v2x, v2y, v2z, nx, ny, nz, r, g, b, a)
            pushTransformed(m, nm, v0x, v0y, v0z, nx, ny, nz, r, g, b, a)
            pushTransformed(m, nm, v2x, v2y, v2z, nx, ny, nz, r, g, b, a)
            pushTransformed(m, nm, v3x, v3y, v3z, nx, ny, nz, r, g, b, a)
        }

        // Front (+Z), Back (-Z), Right (+X), Left (-X), Top (+Y), Bottom (-Y)
        face(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
        face(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
        face(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
        face(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
        face(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
        face(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
    }

    fun addCylinder(
        cx: Float, cy: Float, cz: Float,
        rTop: Float, rBot: Float, height: Float,
        segs: Int = 14,
        color: Color,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        parent: FloatArray? = null
    ) {
        val (local, _) = makeMatrix(cx, cy, cz, rx, ry, rz)
        val m = FloatArray(16)
        if (parent != null) Matrix.multiplyMM(m, 0, parent, 0, local, 0) else System.arraycopy(local, 0, m, 0, 16)
        val inv = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        val nm = FloatArray(16)
        Matrix.transposeM(nm, 0, inv, 0)

        val hy = height * 0.5f
        val r = color.red; val g = color.green; val b = color.blue; val a = color.alpha
        val slopeY = (rBot - rTop) / height.coerceAtLeast(1e-4f)
        val twoPi = (2.0 * PI).toFloat()

        for (i in 0 until segs) {
            val a0 = twoPi * i / segs
            val a1 = twoPi * (i + 1) / segs
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            // Side quad
            val x0b = c0 * rBot; val z0b = s0 * rBot
            val x1b = c1 * rBot; val z1b = s1 * rBot
            val x0t = c0 * rTop; val z0t = s0 * rTop
            val x1t = c1 * rTop; val z1t = s1 * rTop

            pushTransformed(m, nm, x0b, -hy, z0b, c0, slopeY, s0, r, g, b, a)
            pushTransformed(m, nm, x1b, -hy, z1b, c1, slopeY, s1, r, g, b, a)
            pushTransformed(m, nm, x1t, hy, z1t, c1, slopeY, s1, r, g, b, a)
            pushTransformed(m, nm, x0b, -hy, z0b, c0, slopeY, s0, r, g, b, a)
            pushTransformed(m, nm, x1t, hy, z1t, c1, slopeY, s1, r, g, b, a)
            pushTransformed(m, nm, x0t, hy, z0t, c0, slopeY, s0, r, g, b, a)

            // Top cap
            if (rTop > 1e-4f) {
                pushTransformed(m, nm, 0f, hy, 0f, 0f, 1f, 0f, r, g, b, a)
                pushTransformed(m, nm, x1t, hy, z1t, 0f, 1f, 0f, r, g, b, a)
                pushTransformed(m, nm, x0t, hy, z0t, 0f, 1f, 0f, r, g, b, a)
            }
            // Bottom cap
            if (rBot > 1e-4f) {
                pushTransformed(m, nm, 0f, -hy, 0f, 0f, -1f, 0f, r, g, b, a)
                pushTransformed(m, nm, x0b, -hy, z0b, 0f, -1f, 0f, r, g, b, a)
                pushTransformed(m, nm, x1b, -hy, z1b, 0f, -1f, 0f, r, g, b, a)
            }
        }
    }

    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rxRad: Float, ryRad: Float, rzRad: Float,
        rings: Int = 10, segs: Int = 14,
        color: Color,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        parent: FloatArray? = null
    ) {
        val (local, _) = makeMatrix(cx, cy, cz, rx, ry, rz)
        val m = FloatArray(16)
        if (parent != null) Matrix.multiplyMM(m, 0, parent, 0, local, 0) else System.arraycopy(local, 0, m, 0, 16)
        val inv = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        val nm = FloatArray(16)
        Matrix.transposeM(nm, 0, inv, 0)

        val r = color.red; val g = color.green; val b = color.blue; val a = color.alpha
        val pi = PI.toFloat()
        val twoPi = (2.0 * PI).toFloat()

        for (lat in 0 until rings) {
            val t0 = -pi * 0.5f + pi * lat / rings
            val t1 = -pi * 0.5f + pi * (lat + 1) / rings
            val ct0 = cos(t0); val st0 = sin(t0)
            val ct1 = cos(t1); val st1 = sin(t1)
            for (lon in 0 until segs) {
                val p0 = twoPi * lon / segs
                val p1 = twoPi * (lon + 1) / segs
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)

                val n00x = ct0 * cp0; val n00y = st0; val n00z = ct0 * sp0
                val n10x = ct0 * cp1; val n10y = st0; val n10z = ct0 * sp1
                val n11x = ct1 * cp1; val n11y = st1; val n11z = ct1 * sp1
                val n01x = ct1 * cp0; val n01y = st1; val n01z = ct1 * sp0

                pushTransformed(m, nm, n00x * rxRad, n00y * ryRad, n00z * rzRad, n00x, n00y, n00z, r, g, b, a)
                pushTransformed(m, nm, n10x * rxRad, n10y * ryRad, n10z * rzRad, n10x, n10y, n10z, r, g, b, a)
                pushTransformed(m, nm, n11x * rxRad, n11y * ryRad, n11z * rzRad, n11x, n11y, n11z, r, g, b, a)

                pushTransformed(m, nm, n00x * rxRad, n00y * ryRad, n00z * rzRad, n00x, n00y, n00z, r, g, b, a)
                pushTransformed(m, nm, n11x * rxRad, n11y * ryRad, n11z * rzRad, n11x, n11y, n11z, r, g, b, a)
                pushTransformed(m, nm, n01x * rxRad, n01y * ryRad, n01z * rzRad, n01x, n01y, n01z, r, g, b, a)
            }
        }
    }

    fun addTorus(
        cx: Float, cy: Float, cz: Float,
        majorR: Float, minorR: Float,
        segs: Int = 18, sides: Int = 8,
        color: Color,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        parent: FloatArray? = null
    ) {
        val (local, _) = makeMatrix(cx, cy, cz, rx, ry, rz)
        val m = FloatArray(16)
        if (parent != null) Matrix.multiplyMM(m, 0, parent, 0, local, 0) else System.arraycopy(local, 0, m, 0, 16)
        val inv = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        val nm = FloatArray(16)
        Matrix.transposeM(nm, 0, inv, 0)

        val r = color.red; val g = color.green; val b = color.blue; val a = color.alpha
        val twoPi = (2.0 * PI).toFloat()

        for (i in 0 until segs) {
            val u0 = twoPi * i / segs
            val u1 = twoPi * (i + 1) / segs
            val cu0 = cos(u0); val su0 = sin(u0)
            val cu1 = cos(u1); val su1 = sin(u1)
            for (j in 0 until sides) {
                val v0 = twoPi * j / sides
                val v1 = twoPi * (j + 1) / sides
                val cv0 = cos(v0); val sv0 = sin(v0)
                val cv1 = cos(v1); val sv1 = sin(v1)

                fun pt(cu: Float, su: Float, cv: Float, sv: Float): FloatArray {
                    val rr = majorR + minorR * cv
                    return floatArrayOf(rr * cu, rr * su, minorR * sv, cv * cu, cv * su, sv)
                }

                val p00 = pt(cu0, su0, cv0, sv0)
                val p10 = pt(cu1, su1, cv0, sv0)
                val p11 = pt(cu1, su1, cv1, sv1)
                val p01 = pt(cu0, su0, cv1, sv1)

                pushTransformed(m, nm, p00[0], p00[1], p00[2], p00[3], p00[4], p00[5], r, g, b, a)
                pushTransformed(m, nm, p10[0], p10[1], p10[2], p10[3], p10[4], p10[5], r, g, b, a)
                pushTransformed(m, nm, p11[0], p11[1], p11[2], p11[3], p11[4], p11[5], r, g, b, a)

                pushTransformed(m, nm, p00[0], p00[1], p00[2], p00[3], p00[4], p00[5], r, g, b, a)
                pushTransformed(m, nm, p11[0], p11[1], p11[2], p11[3], p11[4], p11[5], r, g, b, a)
                pushTransformed(m, nm, p01[0], p01[1], p01[2], p01[3], p01[4], p01[5], r, g, b, a)
            }
        }
    }

    fun reset() {
        floatCount = 0
    }

    fun writeToDirectBuffer(existing: FloatBuffer?): FloatBuffer {
        val needed = floatCount.coerceAtLeast(10)
        val fb = if (existing != null && existing.capacity() >= needed) {
            existing.clear()
            existing
        } else {
            val cap = maxOf(needed, 65536)
            ByteBuffer.allocateDirect(cap * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        if (floatCount > 0) fb.put(data, 0, floatCount)
        fb.position(0)
        return fb
    }

    fun toFloatBuffer(): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(floatCount * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, floatCount)
        fb.position(0)
        return fb
    }

    companion object {
        const val FLOATS_PER_VERTEX = 10
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}
