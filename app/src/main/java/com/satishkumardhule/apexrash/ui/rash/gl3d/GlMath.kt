package com.satishkumardhule.apexrash.ui.rash.gl3d

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Allocation-free 4x4 matrix math utilities tailored for 60 FPS OpenGL ES 3.0 rendering.
 */
object GlMath {
    fun identity(m: FloatArray) {
        m[0] = 1f; m[1] = 0f; m[2] = 0f; m[3] = 0f
        m[4] = 0f; m[5] = 1f; m[6] = 0f; m[7] = 0f
        m[8] = 0f; m[9] = 0f; m[10] = 1f; m[11] = 0f
        m[12] = 0f; m[13] = 0f; m[14] = 0f; m[15] = 1f
    }

    fun copy(src: FloatArray, dst: FloatArray) {
        System.arraycopy(src, 0, dst, 0, 16)
    }

    fun perspective(out: FloatArray, fovYDeg: Float, aspect: Float, near: Float, far: Float) {
        val f = 1f / tan(Math.toRadians(fovYDeg.toDouble()) * 0.5).toFloat()
        val nf = 1f / (near - far)
        out[0] = f / aspect.coerceAtLeast(0.1f); out[1] = 0f; out[2] = 0f; out[3] = 0f
        out[4] = 0f; out[5] = f; out[6] = 0f; out[7] = 0f
        out[8] = 0f; out[9] = 0f; out[10] = (far + near) * nf; out[11] = -1f
        out[12] = 0f; out[13] = 0f; out[14] = 2f * far * near * nf; out[15] = 0f
    }

    fun ortho(out: FloatArray, left: Float, right: Float, bottom: Float, top: Float, near: Float, far: Float) {
        val lr = 1f / (left - right)
        val bt = 1f / (bottom - top)
        val nf = 1f / (near - far)
        out[0] = -2f * lr; out[1] = 0f; out[2] = 0f; out[3] = 0f
        out[4] = 0f; out[5] = -2f * bt; out[6] = 0f; out[7] = 0f
        out[8] = 0f; out[9] = 0f; out[10] = 2f * nf; out[11] = 0f
        out[12] = (left + right) * lr
        out[13] = (top + bottom) * bt
        out[14] = (far + near) * nf
        out[15] = 1f
    }

    fun lookAt(
        out: FloatArray,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        centerX: Float, centerY: Float, centerZ: Float,
        upX: Float, upY: Float, upZ: Float
    ) {
        var fx = centerX - eyeX
        var fy = centerY - eyeY
        var fz = centerZ - eyeZ
        val rlf = 1f / sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        fx *= rlf; fy *= rlf; fz *= rlf

        var sx = fy * upZ - fz * upY
        var sy = fz * upX - fx * upZ
        var sz = fx * upY - fy * upX
        val rls = 1f / sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-6f)
        sx *= rls; sy *= rls; sz *= rls

        val ux = sy * fz - sz * fy
        val uy = sz * fx - sx * fz
        val uz = sx * fy - sy * fx

        out[0] = sx; out[1] = ux; out[2] = -fx; out[3] = 0f
        out[4] = sy; out[5] = uy; out[6] = -fy; out[7] = 0f
        out[8] = sz; out[9] = uz; out[10] = -fz; out[11] = 0f
        out[12] = -(sx * eyeX + sy * eyeY + sz * eyeZ)
        out[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ)
        out[14] = fx * eyeX + fy * eyeY + fz * eyeZ
        out[15] = 1f
    }

    fun multiply(out: FloatArray, a: FloatArray, b: FloatArray) {
        val a00 = a[0]; val a01 = a[1]; val a02 = a[2]; val a03 = a[3]
        val a10 = a[4]; val a11 = a[5]; val a12 = a[6]; val a13 = a[7]
        val a20 = a[8]; val a21 = a[9]; val a22 = a[10]; val a23 = a[11]
        val a30 = a[12]; val a31 = a[13]; val a32 = a[14]; val a33 = a[15]

        var b0 = b[0]; var b1 = b[1]; var b2 = b[2]; var b3 = b[3]
        out[0] = b0 * a00 + b1 * a10 + b2 * a20 + b3 * a30
        out[1] = b0 * a01 + b1 * a11 + b2 * a21 + b3 * a31
        out[2] = b0 * a02 + b1 * a12 + b2 * a22 + b3 * a32
        out[3] = b0 * a03 + b1 * a13 + b2 * a23 + b3 * a33

        b0 = b[4]; b1 = b[5]; b2 = b[6]; b3 = b[7]
        out[4] = b0 * a00 + b1 * a10 + b2 * a20 + b3 * a30
        out[5] = b0 * a01 + b1 * a11 + b2 * a21 + b3 * a31
        out[6] = b0 * a02 + b1 * a12 + b2 * a22 + b3 * a32
        out[7] = b0 * a03 + b1 * a13 + b2 * a23 + b3 * a33

        b0 = b[8]; b1 = b[9]; b2 = b[10]; b3 = b[11]
        out[8] = b0 * a00 + b1 * a10 + b2 * a20 + b3 * a30
        out[9] = b0 * a01 + b1 * a11 + b2 * a21 + b3 * a31
        out[10] = b0 * a02 + b1 * a12 + b2 * a22 + b3 * a32
        out[11] = b0 * a03 + b1 * a13 + b2 * a23 + b3 * a33

        b0 = b[12]; b1 = b[13]; b2 = b[14]; b3 = b[15]
        out[12] = b0 * a00 + b1 * a10 + b2 * a20 + b3 * a30
        out[13] = b0 * a01 + b1 * a11 + b2 * a21 + b3 * a31
        out[14] = b0 * a02 + b1 * a12 + b2 * a22 + b3 * a32
        out[15] = b0 * a03 + b1 * a13 + b2 * a23 + b3 * a33
    }

    fun translate(m: FloatArray, x: Float, y: Float, z: Float) {
        m[12] += m[0] * x + m[4] * y + m[8] * z
        m[13] += m[1] * x + m[5] * y + m[9] * z
        m[14] += m[2] * x + m[6] * y + m[10] * z
        m[15] += m[3] * x + m[7] * y + m[11] * z
    }

    fun scale(m: FloatArray, sx: Float, sy: Float, sz: Float) {
        m[0] *= sx; m[1] *= sx; m[2] *= sx; m[3] *= sx
        m[4] *= sy; m[5] *= sy; m[6] *= sy; m[7] *= sy
        m[8] *= sz; m[9] *= sz; m[10] *= sz; m[11] *= sz
    }

    fun rotateY(m: FloatArray, rad: Float) {
        val c = cos(rad)
        val s = sin(rad)
        val a0 = m[0]; val a1 = m[1]; val a2 = m[2]; val a3 = m[3]
        val a8 = m[8]; val a9 = m[9]; val a10 = m[10]; val a11 = m[11]
        m[0] = a0 * c - a8 * s
        m[1] = a1 * c - a9 * s
        m[2] = a2 * c - a10 * s
        m[3] = a3 * c - a11 * s
        m[8] = a0 * s + a8 * c
        m[9] = a1 * s + a9 * c
        m[10] = a2 * s + a10 * c
        m[11] = a3 * s + a11 * c
    }

    fun rotateX(m: FloatArray, rad: Float) {
        val c = cos(rad)
        val s = sin(rad)
        val a4 = m[4]; val a5 = m[5]; val a6 = m[6]; val a7 = m[7]
        val a8 = m[8]; val a9 = m[9]; val a10 = m[10]; val a11 = m[11]
        m[4] = a4 * c + a8 * s
        m[5] = a5 * c + a9 * s
        m[6] = a6 * c + a10 * s
        m[7] = a7 * c + a11 * s
        m[8] = a8 * c - a4 * s
        m[9] = a9 * c - a5 * s
        m[10] = a10 * c - a6 * s
        m[11] = a11 * c - a7 * s
    }

    fun rotateZ(m: FloatArray, rad: Float) {
        val c = cos(rad)
        val s = sin(rad)
        val a0 = m[0]; val a1 = m[1]; val a2 = m[2]; val a3 = m[3]
        val a4 = m[4]; val a5 = m[5]; val a6 = m[6]; val a7 = m[7]
        m[0] = a0 * c + a4 * s
        m[1] = a1 * c + a5 * s
        m[2] = a2 * c + a6 * s
        m[3] = a3 * c + a7 * s
        m[4] = a4 * c - a0 * s
        m[5] = a5 * c - a1 * s
        m[6] = a6 * c - a2 * s
        m[7] = a7 * c - a3 * s
    }
}
