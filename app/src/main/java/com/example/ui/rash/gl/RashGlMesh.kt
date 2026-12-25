package com.example.ui.rash.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hardware-cached 3D triangle mesh backed by an OpenGL ES static VBO (with safe
 * FloatBuffer fallback if VBO allocation returns 0 in software/test contexts).
 * Vertex layout (9 floats / 36 bytes): [px, py, pz, nx, ny, nz, r, g, b].
 */
internal class RashGlMesh(private val data: FloatArray) {
    val vertexCount: Int = data.size / 9
    val rawData: FloatArray get() = data
    private var vboId: Int = 0
    private var gpuAttempted: Boolean = false
    private val clientBuf: FloatBuffer = ByteBuffer
        .allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    fun uploadToGpu() {
        if (gpuAttempted) return
        gpuAttempted = true
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            clientBuf.position(0)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, clientBuf, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun draw(posAttr: Int, normAttr: Int, colAttr: Int) {
        if (vertexCount <= 0) return
        if (!gpuAttempted) uploadToGpu()
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, 36, 0)
            GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, 36, 12)
            GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, 36, 24)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            clientBuf.position(0)
            GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, 36, clientBuf)
            clientBuf.position(3)
            GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, 36, clientBuf)
            clientBuf.position(6)
            GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, 36, clientBuf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }
}

internal data class LoftRingY(
    val y: Float,
    val cz: Float,
    val rx: Float,
    val rz: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val pinchFront: Float = 1f
)

internal data class LoftProfileZ(
    val z: Float,
    val yBottom: Float,
    val yTop: Float,
    val halfWBottom: Float,
    val halfWTop: Float,
    val rBottom: Float,
    val gBottom: Float,
    val bBottom: Float,
    val rTop: Float = rBottom,
    val gTop: Float = gBottom,
    val bTop: Float = bBottom
)

/**
 * Smooth sculpted 3D geometry builder supporting analytical per-vertex smooth normals,
 * anatomical lofted torsos & vehicles, organic capsules, curved visors, chamfered
 * armor shells, and beveled racing wheels — eliminating boxy low-poly silhouettes.
 */
internal class RashGlMeshBuilder(initialCapacityFloats: Int = 4096) {
    private var buf = FloatArray(initialCapacityFloats)
    private var count = 0

    private fun ensure(extra: Int) {
        if (count + extra > buf.size) {
            buf = buf.copyOf(maxOf(buf.size * 2, count + extra + 1024))
        }
    }

    private fun pushVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float) {
        ensure(9)
        buf[count++] = x; buf[count++] = y; buf[count++] = z
        buf[count++] = nx; buf[count++] = ny; buf[count++] = nz
        buf[count++] = r; buf[count++] = g; buf[count++] = b
    }

    fun addTri(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float, g: Float, b: Float
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        pushVert(ax, ay, az, nx, ny, nz, r, g, b)
        pushVert(bx, by, bz, nx, ny, nz, r, g, b)
        pushVert(cx, cy, cz, nx, ny, nz, r, g, b)
    }

    fun addSmoothTri(
        ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float, ar: Float, ag: Float, ab: Float,
        bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float, br: Float, bg: Float, bb: Float,
        cx: Float, cy: Float, cz: Float, ncx: Float, ncy: Float, ncz: Float, cr: Float, cg: Float, cb: Float
    ) {
        pushVert(ax, ay, az, nax, nay, naz, ar, ag, ab)
        pushVert(bx, by, bz, nbx, nby, nbz, br, bg, bb)
        pushVert(cx, cy, cz, ncx, ncy, ncz, cr, cg, cb)
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float
    ) {
        addTri(ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b)
        addTri(ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b)
    }

    fun addSmoothQuad(
        ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float, ar: Float, ag: Float, ab: Float,
        bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float, br: Float, bg: Float, bb: Float,
        cx: Float, cy: Float, cz: Float, ncx: Float, ncy: Float, ncz: Float, cr: Float, cg: Float, cb: Float,
        dx: Float, dy: Float, dz: Float, ndx: Float, ndy: Float, ndz: Float, dr: Float, dg: Float, db: Float
    ) {
        addSmoothTri(ax, ay, az, nax, nay, naz, ar, ag, ab, bx, by, bz, nbx, nby, nbz, br, bg, bb, cx, cy, cz, ncx, ncy, ncz, cr, cg, cb)
        addSmoothTri(ax, ay, az, nax, nay, naz, ar, ag, ab, cx, cy, cz, ncx, ncy, ncz, cr, cg, cb, dx, dy, dz, ndx, ndy, ndz, dr, dg, db)
    }

    /** Chamfered/beveled 3D block — replaces harsh sharp boxes with realistic specular edge catches. */
    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        addTaperedBox(cx, cy, cz, sx, sy, sz, 1f, 1f, r, g, b)
    }

    /**
     * Chamfered tapered box: top face is gently beveled so specular highlights wrap around
     * edges instead of snapping abruptly at 90 degrees.
     */
    fun addTaperedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        topScaleX: Float, topScaleZ: Float,
        r: Float, g: Float, b: Float
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val tx = hx * topScaleX; val tz = hz * topScaleZ
        val bevel = minOf(sy * 0.14f, minOf(sx, sz) * 0.12f)
        val y0 = cy - hy
        val yMid = cy + hy - bevel
        val y1 = cy + hy
        val bx = hx + (tx - hx) * ((yMid - y0) / sy.coerceAtLeast(0.001f))
        val bz = hz + (tz - hz) * ((yMid - y0) / sy.coerceAtLeast(0.001f))
        val topInX = (tx - bevel * 0.65f).coerceAtLeast(tx * 0.55f)
        val topInZ = (tz - bevel * 0.65f).coerceAtLeast(tz * 0.55f)

        // Lower body sides
        addQuad(cx - hx, y0, cz + hz, cx + hx, y0, cz + hz, cx + bx, yMid, cz + bz, cx - bx, yMid, cz + bz, r, g, b)
        addQuad(cx + hx, y0, cz - hz, cx - hx, y0, cz - hz, cx - bx, yMid, cz - bz, cx + bx, yMid, cz - bz, r * 0.92f, g * 0.92f, b * 0.94f)
        addQuad(cx - hx, y0, cz - hz, cx - hx, y0, cz + hz, cx - bx, yMid, cz + bz, cx - bx, yMid, cz - bz, r * 0.95f, g * 0.95f, b * 0.96f)
        addQuad(cx + hx, y0, cz + hz, cx + hx, y0, cz - hz, cx + bx, yMid, cz - bz, cx + bx, yMid, cz + bz, r * 0.95f, g * 0.95f, b * 0.96f)

        // Upper beveled edge facets (catches rim & sun highlights smoothly)
        addQuad(cx - bx, yMid, cz + bz, cx + bx, yMid, cz + bz, cx + topInX, y1, cz + topInZ, cx - topInX, y1, cz + topInZ, (r * 1.03f).coerceAtMost(1f), (g * 1.03f).coerceAtMost(1f), (b * 1.03f).coerceAtMost(1f))
        addQuad(cx + bx, yMid, cz - bz, cx - bx, yMid, cz - bz, cx - topInX, y1, cz - topInZ, cx + topInX, y1, cz - topInZ, r * 0.98f, g * 0.98f, b)
        addQuad(cx - bx, yMid, cz - bz, cx - bx, yMid, cz + bz, cx - topInX, y1, cz + topInZ, cx - topInX, y1, cz - topInZ, r, g, b)
        addQuad(cx + bx, yMid, cz + bz, cx + bx, yMid, cz - bz, cx + topInX, y1, cz - topInZ, cx + topInX, y1, cz + topInZ, r, g, b)

        // Top & Bottom
        addQuad(cx - topInX, y1, cz + topInZ, cx + topInX, y1, cz + topInZ, cx + topInX, y1, cz - topInZ, cx - topInX, y1, cz - topInZ, (r * 1.06f).coerceAtMost(1f), (g * 1.06f).coerceAtMost(1f), (b * 1.06f).coerceAtMost(1f))
        addQuad(cx - hx, y0, cz - hz, cx + hx, y0, cz - hz, cx + hx, y0, cz + hz, cx - hx, y0, cz + hz, r * 0.72f, g * 0.72f, b * 0.75f)
    }

    /** Smoothly shaded tapered cylinder along Y with analytical per-vertex radial normals. */
    fun addCylinderY(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        sides: Int = 12, r: Float, g: Float, b: Float
    ) {
        val yTop = yBottom + height
        val slopeN = (radiusBottom - radiusTop) / height.coerceAtLeast(0.01f)
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / sides) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
            val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
            val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
            val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop
            val inv0 = 1f / sqrt(c0 * c0 + slopeN * slopeN + s0 * s0).coerceAtLeast(1e-4f)
            val inv1 = 1f / sqrt(c1 * c1 + slopeN * slopeN + s1 * s1).coerceAtLeast(1e-4f)
            addSmoothQuad(
                x0b, yBottom, z0b, c0 * inv0, slopeN * inv0, s0 * inv0, r, g, b,
                x1b, yBottom, z1b, c1 * inv1, slopeN * inv1, s1 * inv1, r, g, b,
                x1t, yTop, z1t, c1 * inv1, slopeN * inv1, s1 * inv1, r, g, b,
                x0t, yTop, z0t, c0 * inv0, slopeN * inv0, s0 * inv0, r, g, b
            )
            addTri(cx, yTop, cz, x0t, yTop, z0t, x1t, yTop, z1t, r, g, b)
            addTri(cx, yBottom, cz, x1b, yBottom, z1b, x0b, yBottom, z0b, r * 0.8f, g * 0.8f, b * 0.8f)
        }
    }

    /**
     * Sculpted organic limb capsule along Y with muscle bulge & rounded hemisphere joint domes.
     * Eliminates robotic pipe seams at shoulders, elbows, hips, and knees.
     */
    fun addSculptedCapsuleY(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusMid: Float, radiusTop: Float, height: Float,
        sides: Int = 12,
        r: Float, g: Float, b: Float,
        rMid: Float = r, gMid: Float = g, bMid: Float = b
    ) {
        val rings = listOf(
            LoftRingY(yBottom - radiusBottom * 0.55f, cz, radiusBottom * 0.42f, radiusBottom * 0.42f, r * 0.84f, g * 0.84f, b * 0.84f),
            LoftRingY(yBottom, cz, radiusBottom, radiusBottom * 0.96f, r, g, b),
            LoftRingY(yBottom + height * 0.48f, cz, radiusMid, radiusMid * 0.95f, rMid, gMid, bMid),
            LoftRingY(yBottom + height * 0.82f, cz, radiusTop * 1.02f, radiusTop * 0.98f, r, g, b),
            LoftRingY(yBottom + height, cz, radiusTop * 0.92f, radiusTop * 0.88f, r, g, b),
            LoftRingY(yBottom + height + radiusTop * 0.52f, cz, radiusTop * 0.36f, radiusTop * 0.36f, r * 0.96f, g * 0.96f, b * 0.96f)
        )
        addLoftedRingsY(cx, rings, sides = sides, closeEnds = true)
    }

    /**
     * Smoothly lofted multi-ring body along Y with continuous analytical vertex normals.
     * Ideal for organic sculpted tactical torsos, necklines, curved helmets, and aero cowls.
     */
    fun addLoftedRingsY(
        cx: Float,
        rings: List<LoftRingY>,
        sides: Int = 16,
        closeEnds: Boolean = true
    ) {
        if (rings.size < 2) return
        val nRings = rings.size
        val px = Array(nRings) { FloatArray(sides) }
        val py = Array(nRings) { FloatArray(sides) }
        val pz = Array(nRings) { FloatArray(sides) }
        val nx = Array(nRings) { FloatArray(sides) }
        val ny = Array(nRings) { FloatArray(sides) }
        val nz = Array(nRings) { FloatArray(sides) }

        for (ri in 0 until nRings) {
            val rg = rings[ri]
            for (si in 0 until sides) {
                val ang = (si.toFloat() / sides) * (2f * PI.toFloat())
                val c = cos(ang)
                val s = sin(ang)
                val zScale = if (s > 0f) rg.pinchFront else 1f
                px[ri][si] = cx + c * rg.rx
                py[ri][si] = rg.y
                pz[ri][si] = rg.cz + s * rg.rz * zScale
            }
        }
        // Compute smooth vertex normals from horizontal & vertical ring tangents
        for (ri in 0 until nRings) {
            val rPrev = (ri - 1).coerceAtLeast(0)
            val rNext = (ri + 1).coerceAtMost(nRings - 1)
            for (si in 0 until sides) {
                val sPrev = (si - 1 + sides) % sides
                val sNext = (si + 1) % sides
                // Tangent around circumference
                val tx = px[ri][sNext] - px[ri][sPrev]
                val ty = py[ri][sNext] - py[ri][sPrev]
                val tz = pz[ri][sNext] - pz[ri][sPrev]
                // Tangent upward along profile
                val ux = px[rNext][si] - px[rPrev][si]
                val uy = py[rNext][si] - py[rPrev][si]
                val uz = pz[rNext][si] - pz[rPrev][si]
                // Cross (u x t) points outward
                var vnx = uy * tz - uz * ty
                var vny = uz * tx - ux * tz
                var vnz = ux * ty - uy * tx
                val len = sqrt(vnx * vnx + vny * vny + vnz * vnz).coerceAtLeast(1e-5f)
                vnx /= len; vny /= len; vnz /= len
                nx[ri][si] = vnx; ny[ri][si] = vny; nz[ri][si] = vnz
            }
        }
        for (ri in 0 until nRings - 1) {
            val r0 = rings[ri]
            val r1 = rings[ri + 1]
            for (si in 0 until sides) {
                val sn = (si + 1) % sides
                addSmoothQuad(
                    px[ri][si], py[ri][si], pz[ri][si], nx[ri][si], ny[ri][si], nz[ri][si], r0.r, r0.g, r0.b,
                    px[ri][sn], py[ri][sn], pz[ri][sn], nx[ri][sn], ny[ri][sn], nz[ri][sn], r0.r, r0.g, r0.b,
                    px[ri + 1][sn], py[ri + 1][sn], pz[ri + 1][sn], nx[ri + 1][sn], ny[ri + 1][sn], nz[ri + 1][sn], r1.r, r1.g, r1.b,
                    px[ri + 1][si], py[ri + 1][si], pz[ri + 1][si], nx[ri + 1][si], ny[ri + 1][si], nz[ri + 1][si], r1.r, r1.g, r1.b
                )
            }
        }
        if (closeEnds) {
            val bot = rings.first()
            for (si in 0 until sides) {
                val sn = (si + 1) % sides
                addTri(cx, bot.y, bot.cz, px[0][sn], py[0][sn], pz[0][sn], px[0][si], py[0][si], pz[0][si], bot.r * 0.8f, bot.g * 0.8f, bot.b * 0.8f)
            }
            val top = rings.last()
            val last = nRings - 1
            for (si in 0 until sides) {
                val sn = (si + 1) % sides
                addTri(cx, top.y, top.cz, px[last][si], py[last][si], pz[last][si], px[last][sn], py[last][sn], pz[last][sn], top.r, top.g, top.b)
            }
        }
    }

    /**
     * Curved wrap-around helmet visor / ballistic goggles shell with smooth radial normals.
     */
    fun addCurvedVisorArc(
        cx: Float, cy: Float, cz: Float,
        radiusX: Float, radiusZ: Float,
        heightBottom: Float, heightTop: Float,
        halfAngleDeg: Float = 66f,
        slices: Int = 10,
        r: Float, g: Float, b: Float
    ) {
        val halfRad = halfAngleDeg * (PI.toFloat() / 180f)
        for (i in 0 until slices) {
            val t0 = -halfRad + (2f * halfRad) * (i.toFloat() / slices)
            val t1 = -halfRad + (2f * halfRad) * ((i + 1).toFloat() / slices)
            val s0 = sin(t0); val c0 = cos(t0)
            val s1 = sin(t1); val c1 = cos(t1)
            val x0 = cx + s0 * radiusX; val z0 = cz + c0 * radiusZ
            val x1 = cx + s1 * radiusX; val z1 = cz + c1 * radiusZ
            // Slightly inward tucked top edge for aggressive aero visor slant
            val x0t = cx + s0 * (radiusX * 0.96f); val z0t = cz + c0 * (radiusZ * 0.93f)
            val x1t = cx + s1 * (radiusX * 0.96f); val z1t = cz + c1 * (radiusZ * 0.93f)
            val n0Len = sqrt(s0 * s0 + c0 * c0).coerceAtLeast(1e-4f)
            val n1Len = sqrt(s1 * s1 + c1 * c1).coerceAtLeast(1e-4f)
            val n0x = s0 / n0Len; val n0z = c0 / n0Len
            val n1x = s1 / n1Len; val n1z = c1 / n1Len
            addSmoothQuad(
                x0, cy + heightBottom, z0, n0x, -0.05f, n0z, r, g, b,
                x1, cy + heightBottom, z1, n1x, -0.05f, n1z, r, g, b,
                x1t, cy + heightTop, z1t, n1x, 0.20f, n1z, (r * 1.06f).coerceAtMost(1f), (g * 1.06f).coerceAtMost(1f), (b * 1.06f).coerceAtMost(1f),
                x0t, cy + heightTop, z0t, n0x, 0.20f, n0z, (r * 1.06f).coerceAtMost(1f), (g * 1.06f).coerceAtMost(1f), (b * 1.06f).coerceAtMost(1f)
            )
        }
    }

    /**
     * Smoothly lofted cross-section profile along Z (for sculpted superbike fairings,
     * curved automotive hoods, sloped windshields, and fastback car silhouettes).
     */
    fun addLoftedProfileZ(sections: List<LoftProfileZ>) {
        if (sections.size < 2) return
        for (i in 0 until sections.size - 1) {
            val a = sections[i]
            val b = sections[i + 1]
            // Right (+X) contoured flank
            addQuad(
                a.halfWBottom, a.yBottom, a.z,
                b.halfWBottom, b.yBottom, b.z,
                b.halfWTop, b.yTop, b.z,
                a.halfWTop, a.yTop, a.z,
                (a.rBottom + a.rTop) * 0.5f, (a.gBottom + a.gTop) * 0.5f, (a.bBottom + a.bTop) * 0.5f
            )
            // Left (-X) contoured flank
            addQuad(
                -b.halfWBottom, b.yBottom, b.z,
                -a.halfWBottom, a.yBottom, a.z,
                -a.halfWTop, a.yTop, a.z,
                -b.halfWTop, b.yTop, b.z,
                (a.rBottom + a.rTop) * 0.5f, (a.gBottom + a.gTop) * 0.5f, (a.bBottom + a.bTop) * 0.5f
            )
            // Upper surface (hood / windshield / roof / fairing top)
            addQuad(
                -a.halfWTop, a.yTop, a.z,
                a.halfWTop, a.yTop, a.z,
                b.halfWTop, b.yTop, b.z,
                -b.halfWTop, b.yTop, b.z,
                (a.rTop + b.rTop) * 0.5f, (a.gTop + b.gTop) * 0.5f, (a.bTop + b.bTop) * 0.5f
            )
            // Underbelly
            addQuad(
                a.halfWBottom, a.yBottom, a.z,
                -a.halfWBottom, a.yBottom, a.z,
                -b.halfWBottom, b.yBottom, b.z,
                b.halfWBottom, b.yBottom, b.z,
                a.rBottom * 0.55f, a.gBottom * 0.55f, a.bBottom * 0.58f
            )
        }
        val first = sections.first()
        addQuad(
            -first.halfWBottom, first.yBottom, first.z,
            first.halfWBottom, first.yBottom, first.z,
            first.halfWTop, first.yTop, first.z,
            -first.halfWTop, first.yTop, first.z,
            first.rBottom * 0.85f, first.gBottom * 0.85f, first.bBottom * 0.88f
        )
        val last = sections.last()
        addQuad(
            last.halfWBottom, last.yBottom, last.z,
            -last.halfWBottom, last.yBottom, last.z,
            -last.halfWTop, last.yTop, last.z,
            last.halfWTop, last.yTop, last.z,
            last.rBottom * 0.90f, last.gBottom * 0.90f, last.bBottom * 0.92f
        )
    }

    /** Beveled tire & spoked alloy wheel along X-axis. */
    fun addWheelX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float,
        sides: Int = 18,
        tireR: Float, tireG: Float, tireB: Float,
        rimR: Float, rimG: Float, rimB: Float
    ) {
        val hx = width * 0.5f
        val innerX = hx * 0.78f
        val shoulderR = radius * 0.92f
        val rimRad = radius * 0.62f
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / sides) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val y0 = cy + c0 * radius; val z0 = cz + s0 * radius
            val y1 = cy + c1 * radius; val z1 = cz + s1 * radius
            val sy0 = cy + c0 * shoulderR; val sz0 = cz + s0 * shoulderR
            val sy1 = cy + c1 * shoulderR; val sz1 = cz + s1 * shoulderR
            val ry0 = cy + c0 * rimRad; val rz0 = cz + s0 * rimRad
            val ry1 = cy + c1 * rimRad; val rz1 = cz + s1 * rimRad

            // Smooth rounded racing tire crown + shoulder chamfers
            addSmoothQuad(
                cx - innerX, y0, z0, 0f, c0, s0, tireR, tireG, tireB,
                cx - innerX, y1, z1, 0f, c1, s1, tireR, tireG, tireB,
                cx + innerX, y1, z1, 0f, c1, s1, tireR, tireG, tireB,
                cx + innerX, y0, z0, 0f, c0, s0, tireR, tireG, tireB
            )
            addSmoothQuad(
                cx + innerX, y0, z0, 0.35f, c0 * 0.9f, s0 * 0.9f, tireR, tireG, tireB,
                cx + innerX, y1, z1, 0.35f, c1 * 0.9f, s1 * 0.9f, tireR, tireG, tireB,
                cx + hx, sy1, sz1, 0.72f, c1 * 0.6f, s1 * 0.6f, tireR * 1.12f, tireG * 1.12f, tireB * 1.12f,
                cx + hx, sy0, sz0, 0.72f, c0 * 0.6f, s0 * 0.6f, tireR * 1.12f, tireG * 1.12f, tireB * 1.12f
            )
            addSmoothQuad(
                cx - hx, sy0, sz0, -0.72f, c0 * 0.6f, s0 * 0.6f, tireR * 1.12f, tireG * 1.12f, tireB * 1.12f,
                cx - hx, sy1, sz1, -0.72f, c1 * 0.6f, s1 * 0.6f, tireR * 1.12f, tireG * 1.12f, tireB * 1.12f,
                cx - innerX, y1, z1, -0.35f, c1 * 0.9f, s1 * 0.9f, tireR, tireG, tireB,
                cx - innerX, y0, z0, -0.35f, c0 * 0.9f, s0 * 0.9f, tireR, tireG, tireB
            )

            // Sidewalls + alternating alloy spokes
            val spk = if (i % 3 == 0) 1.08f else 0.74f
            addTri(cx + hx, cy, cz, cx + hx, ry0, rz0, cx + hx, ry1, rz1, rimR * spk, rimG * spk, rimB * spk)
            addQuad(cx + hx, ry0, rz0, cx + hx, sy0, sz0, cx + hx, sy1, sz1, cx + hx, ry1, rz1, tireR * 1.15f, tireG * 1.15f, tireB * 1.15f)
            addTri(cx - hx, cy, cz, cx - hx, ry1, rz1, cx - hx, ry0, rz0, rimR * spk, rimG * spk, rimB * spk)
            addQuad(cx - hx, ry1, rz1, cx - hx, sy1, sz1, cx - hx, sy0, sz0, cx - hx, ry0, rz0, tireR * 1.15f, tireG * 1.15f, tireB * 1.15f)
        }
    }

    /** Smooth ellipsoid dome/sphere with true analytical per-vertex normals. */
    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 8, slices: Int = 14,
        r: Float, g: Float, b: Float
    ) {
        val invRx = 1f / rx.coerceAtLeast(1e-4f)
        val invRy = 1f / ry.coerceAtLeast(1e-4f)
        val invRz = 1f / rz.coerceAtLeast(1e-4f)
        fun smoothNorm(dx: Float, dy: Float, dz: Float): Triple<Float, Float, Float> {
            val nx = dx * invRx; val ny = dy * invRy; val nz = dz * invRz
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            return Triple(nx / l, ny / l, nz / l)
        }
        for (st in 0 until stacks) {
            val v0 = (st.toFloat() / stacks - 0.5f) * PI.toFloat()
            val v1 = ((st + 1).toFloat() / stacks - 0.5f) * PI.toFloat()
            val cv0 = cos(v0); val sv0 = sin(v0)
            val cv1 = cos(v1); val sv1 = sin(v1)
            for (sl in 0 until slices) {
                val u0 = (sl.toFloat() / slices) * 2f * PI.toFloat()
                val u1 = ((sl + 1).toFloat() / slices) * 2f * PI.toFloat()
                val cu0 = cos(u0); val su0 = sin(u0)
                val cu1 = cos(u1); val su1 = sin(u1)
                val ax = cv0 * cu0 * rx; val ay = sv0 * ry; val az = cv0 * su0 * rz
                val bx = cv0 * cu1 * rx; val by = sv0 * ry; val bz = cv0 * su1 * rz
                val cxp = cv1 * cu1 * rx; val cyp = sv1 * ry; val czp = cv1 * su1 * rz
                val dx = cv1 * cu0 * rx; val dy = sv1 * ry; val dz = cv1 * su0 * rz
                val na = smoothNorm(ax, ay, az)
                val nb = smoothNorm(bx, by, bz)
                val nc = smoothNorm(cxp, cyp, czp)
                val nd = smoothNorm(dx, dy, dz)
                addSmoothQuad(
                    cx + ax, cy + ay, cz + az, na.first, na.second, na.third, r, g, b,
                    cx + bx, cy + by, cz + bz, nb.first, nb.second, nb.third, r, g, b,
                    cx + cxp, cy + cyp, cz + czp, nc.first, nc.second, nc.third, r, g, b,
                    cx + dx, cy + dy, cz + dz, nd.first, nd.second, nd.third, r, g, b
                )
            }
        }
    }

    /** Appends a Catmull-Clark subdivided organic surface into this mesh builder. */
    fun addSubdividedMesh(meshData: RashSubdivision.MeshData) {
        val interleaved = meshData.toInterleaved9Floats()
        ensure(interleaved.size)
        System.arraycopy(interleaved, 0, buf, count, interleaved.size)
        count += interleaved.size
    }

    /** Appends a smoothly Catmull-Clark subdivided shell (organic rounded chest plates, fairings, pouches). */
    fun addSubdividedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        topTaperX: Float = 0.92f, topTaperZ: Float = 0.92f,
        bottomTaperX: Float = 1f, bottomTaperZ: Float = 1f,
        iterations: Int = 2
    ) {
        val (verts, faces) = RashSubdivision.makeBoxCage(
            cx = cx, cy = cy, cz = cz,
            hw = sx * 0.5f, hh = sy * 0.5f, hd = sz * 0.5f,
            r = r, g = g, b = b,
            topTaperX = topTaperX, topTaperZ = topTaperZ,
            bottomTaperX = bottomTaperX, bottomTaperZ = bottomTaperZ
        )
        addSubdividedMesh(RashSubdivision.subdivide(verts, faces, iterations))
    }

    fun build(): RashGlMesh = RashGlMesh(buf.copyOf(count))
}
