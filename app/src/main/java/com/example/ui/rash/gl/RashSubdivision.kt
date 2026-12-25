package com.example.ui.rash.gl

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Catmull-Clark Subdivision Surface Engine adapted cleanly for Android/Kotlin from
 * open-source Catmull-Clark & half-edge mesh processing patterns (P-5/CatmullClark-Java, jBMesh).
 *
 * Transforms low-polygon quad/triangle control cages into organically smooth double-curved
 * surfaces with stitched seams, smooth vertex attributes (RGB/UV), and area-weighted vertex normals.
 */
internal object RashSubdivision {

    data class ControlVert(
        val x: Float,
        val y: Float,
        val z: Float,
        val u: Float = 0f,
        val v: Float = 0f,
        val r: Float = 1f,
        val g: Float = 1f,
        val b: Float = 1f
    )

    data class MeshData(
        val positions: FloatArray,
        val normals: FloatArray,
        val uvs: FloatArray,
        val colors: FloatArray,
        val indices: IntArray
    ) {
        val vertexCount: Int get() = positions.size / 3
        val triangleCount: Int get() = indices.size / 3

        fun toInterleaved9Floats(): FloatArray {
            val out = FloatArray(indices.size * 9)
            var o = 0
            for (idx in indices) {
                val p = idx * 3
                out[o++] = positions[p]
                out[o++] = positions[p + 1]
                out[o++] = positions[p + 2]
                out[o++] = normals[p]
                out[o++] = normals[p + 1]
                out[o++] = normals[p + 2]
                out[o++] = colors[p]
                out[o++] = colors[p + 1]
                out[o++] = colors[p + 2]
            }
            return out
        }
    }

    private data class EdgeKey(val a: Int, val b: Int) {
        companion object {
            fun of(i0: Int, i1: Int): EdgeKey = if (i0 < i1) EdgeKey(i0, i1) else EdgeKey(i1, i0)
        }
    }

    /**
     * Runs [iterations] passes of Catmull-Clark subdivision on [vertices] and quad/tri [faces].
     * Each face contains 3 or 4 vertex indices in counter-clockwise winding order.
     */
    fun subdivide(
        vertices: List<ControlVert>,
        faces: List<IntArray>,
        iterations: Int = 2
    ): MeshData {
        var curVerts = vertices
        var curFaces = faces

        repeat(iterations.coerceIn(0, 3)) {
            val next = stepCatmullClark(curVerts, curFaces)
            curVerts = next.first
            curFaces = next.second
        }

        return triangulateAndComputeNormals(curVerts, curFaces)
    }

    /**
     * Builds a closed box control cage suitable for organic Catmull-Clark smoothing
     * (rounded helmets, chest plates, armored pauldrons, fuel tanks, moto fairings).
     */
    fun makeBoxCage(
        cx: Float, cy: Float, cz: Float,
        hw: Float, hh: Float, hd: Float,
        r: Float, g: Float, b: Float,
        topTaperX: Float = 1f, topTaperZ: Float = 1f,
        bottomTaperX: Float = 1f, bottomTaperZ: Float = 1f
    ): Pair<List<ControlVert>, List<IntArray>> {
        val verts = listOf(
            ControlVert(cx - hw * bottomTaperX, cy - hh, cz + hd * bottomTaperZ, 0.0f, 1.0f, r * 0.90f, g * 0.90f, b * 0.90f), // 0: L B F
            ControlVert(cx + hw * bottomTaperX, cy - hh, cz + hd * bottomTaperZ, 0.5f, 1.0f, r * 0.90f, g * 0.90f, b * 0.90f), // 1: R B F
            ControlVert(cx + hw * bottomTaperX, cy - hh, cz - hd * bottomTaperZ, 1.0f, 1.0f, r * 0.84f, g * 0.84f, b * 0.84f), // 2: R B B
            ControlVert(cx - hw * bottomTaperX, cy - hh, cz - hd * bottomTaperZ, 0.5f, 1.0f, r * 0.84f, g * 0.84f, b * 0.84f), // 3: L B B
            ControlVert(cx - hw * topTaperX, cy + hh, cz + hd * topTaperZ, 0.0f, 0.0f, r, g, b),                              // 4: L T F
            ControlVert(cx + hw * topTaperX, cy + hh, cz + hd * topTaperZ, 0.5f, 0.0f, r, g, b),                              // 5: R T F
            ControlVert(cx + hw * topTaperX, cy + hh, cz - hd * topTaperZ, 1.0f, 0.0f, r * 0.96f, g * 0.96f, b * 0.96f),      // 6: R T B
            ControlVert(cx - hw * topTaperX, cy + hh, cz - hd * topTaperZ, 0.5f, 0.0f, r * 0.96f, g * 0.96f, b * 0.96f)       // 7: L T B
        )
        val faces = listOf(
            intArrayOf(0, 1, 5, 4), // front +Z
            intArrayOf(1, 2, 6, 5), // right +X
            intArrayOf(2, 3, 7, 6), // back -Z
            intArrayOf(3, 0, 4, 7), // left -X
            intArrayOf(4, 5, 6, 7), // top +Y
            intArrayOf(3, 2, 1, 0)  // bottom -Y
        )
        return verts to faces
    }

    private fun stepCatmullClark(
        verts: List<ControlVert>,
        faces: List<IntArray>
    ): Pair<List<ControlVert>, List<IntArray>> {
        val nextVerts = ArrayList<ControlVert>(verts.size + faces.size * 3)

        // 1. Face points (centroid of each face)
        val facePointIndices = IntArray(faces.size)
        val vertAdjFaces = Array(verts.size) { ArrayList<Int>(6) }
        val edgeAdjFaces = HashMap<EdgeKey, ArrayList<Int>>(faces.size * 2)
        val vertAdjEdges = Array(verts.size) { HashSet<EdgeKey>(6) }

        for (fIdx in faces.indices) {
            val f = faces[fIdx]
            var sx = 0f; var sy = 0f; var sz = 0f
            var su = 0f; var sv = 0f
            var sr = 0f; var sg = 0f; var sb = 0f
            for (i in f.indices) {
                val vi = f[i]
                val v = verts[vi]
                sx += v.x; sy += v.y; sz += v.z
                su += v.u; sv += v.v
                sr += v.r; sg += v.g; sb += v.b
                vertAdjFaces[vi].add(fIdx)

                val viNext = f[(i + 1) % f.size]
                val ek = EdgeKey.of(vi, viNext)
                edgeAdjFaces.getOrPut(ek) { ArrayList(2) }.add(fIdx)
                vertAdjEdges[vi].add(ek)
                vertAdjEdges[viNext].add(ek)
            }
            val inv = 1f / f.size.coerceAtLeast(1)
            facePointIndices[fIdx] = verts.size + nextVerts.size
            nextVerts.add(
                ControlVert(
                    sx * inv, sy * inv, sz * inv,
                    su * inv, sv * inv,
                    sr * inv, sg * inv, sb * inv
                )
            )
        }

        // Compute offset for new vertex list: [updatedOriginalVerts (0..verts.size-1), facePoints, edgePoints]
        val finalVerts = ArrayList<ControlVert>(verts.size + faces.size + edgeAdjFaces.size)

        // 2. Update original control vertices using standard Catmull-Clark rule: (F + 2R + (n - 3)P) / n
        for (vi in verts.indices) {
            val p = verts[vi]
            val adjFaces = vertAdjFaces[vi]
            val adjEdges = vertAdjEdges[vi]
            val n = adjFaces.size
            val boundaryEdges = adjEdges.filter { (edgeAdjFaces[it]?.size ?: 0) < 2 }

            if (boundaryEdges.isNotEmpty() || n < 3 || n != adjEdges.size) {
                // Boundary / crease rule: average of edge midpoints + P
                var rx = 0f; var ry = 0f; var rz = 0f
                var ru = 0f; var rv = 0f; var rr = 0f; var rg = 0f; var rb = 0f
                val targetEdges = if (boundaryEdges.isNotEmpty()) boundaryEdges else adjEdges.toList()
                for (e in targetEdges) {
                    val otherIdx = if (e.a == vi) e.b else e.a
                    val o = verts[otherIdx]
                    rx += (p.x + o.x) * 0.5f; ry += (p.y + o.y) * 0.5f; rz += (p.z + o.z) * 0.5f
                    ru += (p.u + o.u) * 0.5f; rv += (p.v + o.v) * 0.5f
                    rr += (p.r + o.r) * 0.5f; rg += (p.g + o.g) * 0.5f; rb += (p.b + o.b) * 0.5f
                }
                val div = (targetEdges.size + 1).toFloat()
                finalVerts.add(
                    ControlVert(
                        (rx + p.x) / div, (ry + p.y) / div, (rz + p.z) / div,
                        (ru + p.u) / div, (rv + p.v) / div,
                        (rr + p.r) / div, (rg + p.g) / div, (rb + p.b) / div
                    )
                )
            } else {
                var fx = 0f; var fy = 0f; var fz = 0f
                var fu = 0f; var fv = 0f; var fr = 0f; var fg = 0f; var fb = 0f
                for (fIdx in adjFaces) {
                    val fp = nextVerts[fIdx]
                    fx += fp.x; fy += fp.y; fz += fp.z
                    fu += fp.u; fv += fp.v; fr += fp.r; fg += fp.g; fb += fp.b
                }
                val invN = 1f / n
                fx *= invN; fy *= invN; fz *= invN
                fu *= invN; fv *= invN; fr *= invN; fg *= invN; fb *= invN

                var rx = 0f; var ry = 0f; var rz = 0f
                var ru = 0f; var rv = 0f; var rr = 0f; var rg = 0f; var rb = 0f
                for (e in adjEdges) {
                    val a = verts[e.a]; val b = verts[e.b]
                    rx += (a.x + b.x) * 0.5f; ry += (a.y + b.y) * 0.5f; rz += (a.z + b.z) * 0.5f
                    ru += (a.u + b.u) * 0.5f; rv += (a.v + b.v) * 0.5f
                    rr += (a.r + b.r) * 0.5f; rg += (a.g + b.g) * 0.5f; rb += (a.b + b.b) * 0.5f
                }
                rx *= invN; ry *= invN; rz *= invN
                ru *= invN; rv *= invN; rr *= invN; rg *= invN; rb *= invN

                val w = (n - 3).toFloat()
                finalVerts.add(
                    ControlVert(
                        (fx + 2f * rx + w * p.x) * invN,
                        (fy + 2f * ry + w * p.y) * invN,
                        (fz + 2f * rz + w * p.z) * invN,
                        (fu + 2f * ru + w * p.u) * invN,
                        (fv + 2f * rv + w * p.v) * invN,
                        (fr + 2f * rr + w * p.r) * invN,
                        (fg + 2f * rg + w * p.g) * invN,
                        (fb + 2f * rb + w * p.b) * invN
                    )
                )
            }
        }

        // Append face points right after updated vertices
        finalVerts.addAll(nextVerts)

        // 3. Edge points (average of 2 endpoints + adjacent face points)
        val edgePointIndices = HashMap<EdgeKey, Int>(edgeAdjFaces.size)
        for ((ek, adjF) in edgeAdjFaces) {
            val a = verts[ek.a]
            val b = verts[ek.b]
            val idx = finalVerts.size
            edgePointIndices[ek] = idx
            if (adjF.size >= 2) {
                val f0 = nextVerts[adjF[0]]
                val f1 = nextVerts[adjF[1]]
                finalVerts.add(
                    ControlVert(
                        (a.x + b.x + f0.x + f1.x) * 0.25f,
                        (a.y + b.y + f0.y + f1.y) * 0.25f,
                        (a.z + b.z + f0.z + f1.z) * 0.25f,
                        (a.u + b.u + f0.u + f1.u) * 0.25f,
                        (a.v + b.v + f0.v + f1.v) * 0.25f,
                        (a.r + b.r + f0.r + f1.r) * 0.25f,
                        (a.g + b.g + f0.g + f1.g) * 0.25f,
                        (a.b + b.b + f0.b + f1.b) * 0.25f
                    )
                )
            } else {
                finalVerts.add(
                    ControlVert(
                        (a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, (a.z + b.z) * 0.5f,
                        (a.u + b.u) * 0.5f, (a.v + b.v) * 0.5f,
                        (a.r + b.r) * 0.5f, (a.g + b.g) * 0.5f, (a.b + b.b) * 0.5f
                    )
                )
            }
        }

        // 4. Emit subdivided quad faces
        val nextFaces = ArrayList<IntArray>(faces.size * 4)
        for (fIdx in faces.indices) {
            val f = faces[fIdx]
            val fp = facePointIndices[fIdx]
            val k = f.size
            for (i in 0 until k) {
                val curr = f[i]
                val next = f[(i + 1) % k]
                val prev = f[(i - 1 + k) % k]
                val eNext = edgePointIndices.getValue(EdgeKey.of(curr, next))
                val ePrev = edgePointIndices.getValue(EdgeKey.of(prev, curr))
                nextFaces.add(intArrayOf(curr, eNext, fp, ePrev))
            }
        }

        return finalVerts to nextFaces
    }

    private fun triangulateAndComputeNormals(
        verts: List<ControlVert>,
        faces: List<IntArray>
    ): MeshData {
        val n = verts.size
        val positions = FloatArray(n * 3)
        val normals = FloatArray(n * 3)
        val uvs = FloatArray(n * 2)
        val colors = FloatArray(n * 3)

        for (i in verts.indices) {
            val v = verts[i]
            positions[i * 3] = v.x
            positions[i * 3 + 1] = v.y
            positions[i * 3 + 2] = v.z
            uvs[i * 2] = v.u
            uvs[i * 2 + 1] = v.v
            colors[i * 3] = v.r.coerceIn(0f, 1f)
            colors[i * 3 + 1] = v.g.coerceIn(0f, 1f)
            colors[i * 3 + 2] = v.b.coerceIn(0f, 1f)
        }

        val triList = ArrayList<Int>(faces.size * 6)
        for (f in faces) {
            if (f.size < 3) continue
            for (i in 1 until f.size - 1) {
                val i0 = f[0]
                val i1 = f[i]
                val i2 = f[i + 1]
                triList.add(i0); triList.add(i1); triList.add(i2)

                // Accumulate area-weighted face normal onto vertices for smooth shading
                val ax = positions[i0 * 3]; val ay = positions[i0 * 3 + 1]; val az = positions[i0 * 3 + 2]
                val bx = positions[i1 * 3]; val by = positions[i1 * 3 + 1]; val bz = positions[i1 * 3 + 2]
                val cx = positions[i2 * 3]; val cy = positions[i2 * 3 + 1]; val cz = positions[i2 * 3 + 2]
                val ux = bx - ax; val uy = by - ay; val uz = bz - az
                val vx = cx - ax; val vy = cy - ay; val vz = cz - az
                val fnx = uy * vz - uz * vy
                val fny = uz * vx - ux * vz
                val fnz = ux * vy - uy * vx

                for (vi in intArrayOf(i0, i1, i2)) {
                    normals[vi * 3] += fnx
                    normals[vi * 3 + 1] += fny
                    normals[vi * 3 + 2] += fnz
                }
            }
        }

        for (i in 0 until n) {
            val nx = normals[i * 3]
            val ny = normals[i * 3 + 1]
            val nz = normals[i * 3 + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) {
                normals[i * 3] = nx / len
                normals[i * 3 + 1] = ny / len
                normals[i * 3 + 2] = nz / len
            } else {
                normals[i * 3] = 0f
                normals[i * 3 + 1] = 1f
                normals[i * 3 + 2] = 0f
            }
            // Ensure zero NaN safety
            if (abs(positions[i * 3]).isNaN()) positions[i * 3] = 0f
        }

        return MeshData(
            positions = positions,
            normals = normals,
            uvs = uvs,
            colors = colors,
            indices = triList.toIntArray()
        )
    }
}
