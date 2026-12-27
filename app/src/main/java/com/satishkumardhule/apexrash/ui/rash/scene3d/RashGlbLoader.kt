package com.satishkumardhule.apexrash.ui.rash.scene3d

import android.content.Context
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin, zero-dependency glTF 2.0 binary (.glb) loader targeting our
 * interleaved OpenGL ES 2.0 [RashMeshBuilder].
 *
 * Supports:
 * - Uncompressed glTF 2.0 binary chunks (JSON + BIN) with interleaved `byteStride`
 * - Node hierarchy transforms (matrix or TRS quaternion)
 * - Optional single-frame skeletal animation pose evaluation (LINEAR/STEP + slerp)
 * - Linear blend skinning (4 joints/weights per vertex) for positions & normals
 * - Material `baseColorFactor` (linear -> sRGB) + optional per-material color overrides
 * - Mesh exclusion by name (e.g. hiding cyber blade on BUSTED/WRECKED)
 * - `COLOR_0` float vertex color modulation
 */
internal object RashGlbLoader {

    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942 // "BIN\0"

    private const val COMP_BYTE = 5120
    private const val COMP_UBYTE = 5121
    private const val COMP_SHORT = 5122
    private const val COMP_USHORT = 5123
    private const val COMP_UINT = 5125
    private const val COMP_FLOAT = 5126

    private val rawCache = ConcurrentHashMap<String, ParsedGlb>()

    private class ParsedGlb(
        val gltf: JSONObject,
        val bin: ByteArray
    )

    data class LoadOptions(
        val animationName: String? = null,
        val animationTimeNorm: Float = 0f,
        val uniformScale: Float = 1f,
        val groundToZeroY: Boolean = true,
        val materialOverrides: Map<String, Color> = emptyMap(),
        val excludeMeshNames: Set<String> = emptySet(),
        val excludeNodeNames: Set<String> = emptySet(),
        val rootTransform: FloatArray? = null,
        val brightnessBoost: Float = 1.0f
    )

    fun appendGlb(
        context: Context,
        assetPath: String,
        target: RashMeshBuilder,
        options: LoadOptions = LoadOptions()
    ): Boolean {
        return runCatching {
            val parsed = rawCache.getOrPut(assetPath) {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                parseGlbBytes(bytes)
            }
            emitGlbIntoBuilder(parsed, target, options)
            true
        }.getOrElse { false }
    }

    private fun parseGlbBytes(bytes: ByteArray): ParsedGlb {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        val version = bb.int
        val totalLen = bb.int
        require(magic == GLB_MAGIC && version == 2 && totalLen <= bytes.size) {
            "Invalid GLB header"
        }

        var jsonText: String? = null
        var binBytes: ByteArray? = null

        while (bb.remaining() >= 8) {
            val chunkLen = bb.int
            val chunkType = bb.int
            if (chunkLen < 0 || bb.remaining() < chunkLen) break
            when (chunkType) {
                CHUNK_JSON -> {
                    val buf = ByteArray(chunkLen)
                    bb.get(buf)
                    jsonText = String(buf, Charsets.UTF_8)
                }
                CHUNK_BIN -> {
                    val buf = ByteArray(chunkLen)
                    bb.get(buf)
                    binBytes = buf
                }
                else -> {
                    bb.position(bb.position() + chunkLen)
                }
            }
        }

        require(jsonText != null && binBytes != null) { "GLB missing JSON or BIN chunk" }
        return ParsedGlb(JSONObject(jsonText), binBytes)
    }

    private fun emitGlbIntoBuilder(
        parsed: ParsedGlb,
        target: RashMeshBuilder,
        opts: LoadOptions
    ) {
        val gltf = parsed.gltf
        val bin = parsed.bin
        val nodes = gltf.optJSONArray("nodes") ?: return
        val meshes = gltf.optJSONArray("meshes") ?: return
        val materials = gltf.optJSONArray("materials")
        val accessors = gltf.optJSONArray("accessors") ?: return
        val bufferViews = gltf.optJSONArray("bufferViews") ?: return

        val nodeCount = nodes.length()
        val localT = Array(nodeCount) { FloatArray(3) }
        val localR = Array(nodeCount) { floatArrayOf(0f, 0f, 0f, 1f) }
        val localS = Array(nodeCount) { floatArrayOf(1f, 1f, 1f) }
        val localMatOverride = arrayOfNulls<FloatArray>(nodeCount)
        val parentOf = IntArray(nodeCount) { -1 }

        for (i in 0 until nodeCount) {
            val n = nodes.getJSONObject(i)
            n.optJSONArray("matrix")?.let { arr ->
                localMatOverride[i] = FloatArray(16) { arr.getDouble(it).toFloat() }
            }
            n.optJSONArray("translation")?.let { arr ->
                localT[i][0] = arr.getDouble(0).toFloat()
                localT[i][1] = arr.getDouble(1).toFloat()
                localT[i][2] = arr.getDouble(2).toFloat()
            }
            n.optJSONArray("rotation")?.let { arr ->
                localR[i][0] = arr.getDouble(0).toFloat()
                localR[i][1] = arr.getDouble(1).toFloat()
                localR[i][2] = arr.getDouble(2).toFloat()
                localR[i][3] = arr.getDouble(3).toFloat()
            }
            n.optJSONArray("scale")?.let { arr ->
                localS[i][0] = arr.getDouble(0).toFloat()
                localS[i][1] = arr.getDouble(1).toFloat()
                localS[i][2] = arr.getDouble(2).toFloat()
            }
            n.optJSONArray("children")?.let { ch ->
                for (c in 0 until ch.length()) {
                    val ci = ch.getInt(c)
                    if (ci in 0 until nodeCount) parentOf[ci] = i
                }
            }
        }

        // Apply single-frame pose from named animation clip when requested
        if (opts.animationName != null) {
            val anims = gltf.optJSONArray("animations")
            val clip = findAnimation(anims, opts.animationName)
            if (clip != null) {
                val samplers = clip.getJSONArray("samplers")
                val channels = clip.getJSONArray("channels")
                val tNorm = opts.animationTimeNorm.coerceIn(0f, 1f)
                for (c in 0 until channels.length()) {
                    val ch = channels.getJSONObject(c)
                    val targetObj = ch.getJSONObject("target")
                    val nodeIdx = targetObj.optInt("node", -1)
                    if (nodeIdx !in 0 until nodeCount) continue
                    val path = targetObj.optString("path")
                    val sp = samplers.getJSONObject(ch.getInt("sampler"))
                    val interp = sp.optString("interpolation", "LINEAR")
                    val inAcc = accessors.getJSONObject(sp.getInt("input"))
                    val outAcc = accessors.getJSONObject(sp.getInt("output"))
                    val times = readFloatAccessor(bin, bufferViews, inAcc)
                    val vals = readFloatAccessor(bin, bufferViews, outAcc)
                    if (times.isEmpty() || vals.isEmpty()) continue
                    val dur = times.last()
                    val t = if (dur > 0f) dur * tNorm else 0f
                    val compCount = when (path) {
                        "rotation" -> 4
                        else -> 3
                    }
                    val (i0, i1, frac) = findKeyframeSpan(times, t)
                    val useStep = interp == "STEP" || i0 == i1
                    when (path) {
                        "translation" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) {
                                copyVec(vals, i0 * compCount, localT[nodeIdx], 3)
                            } else {
                                lerpVec(vals, i0 * 3, i1 * 3, frac, localT[nodeIdx], 3)
                            }
                        }
                        "scale" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) {
                                copyVec(vals, i0 * compCount, localS[nodeIdx], 3)
                            } else {
                                lerpVec(vals, i0 * 3, i1 * 3, frac, localS[nodeIdx], 3)
                            }
                        }
                        "rotation" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) {
                                copyVec(vals, i0 * 4, localR[nodeIdx], 4)
                            } else {
                                slerpQuat(vals, i0 * 4, i1 * 4, frac, localR[nodeIdx])
                            }
                        }
                    }
                }
            }
        }

        // Compute world transform for every node
        val worldMats = arrayOfNulls<FloatArray>(nodeCount)
        fun getWorld(i: Int): FloatArray {
            worldMats[i]?.let { return it }
            val local = localMatOverride[i] ?: trsMatrix(localT[i], localR[i], localS[i])
            val p = parentOf[i]
            val out = if (p >= 0) {
                FloatArray(16).also { Matrix.multiplyMM(it, 0, getWorld(p), 0, local, 0) }
            } else {
                local.copyOf()
            }
            worldMats[i] = out
            return out
        }

        // Collect triangle vertices first so we can ground minY cleanly to 0 before final transform
        val skins = gltf.optJSONArray("skins")
        val jointMatsCache = HashMap<Int, Array<FloatArray>>()
        fun getSkinJointMatrices(skinIdx: Int): Array<FloatArray>? {
            if (skins == null || skinIdx !in 0 until skins.length()) return null
            jointMatsCache[skinIdx]?.let { return it }
            val skin = skins.getJSONObject(skinIdx)
            val jointsArr = skin.getJSONArray("joints")
            val ibmData = if (skin.has("inverseBindMatrices")) {
                readFloatAccessor(bin, bufferViews, accessors.getJSONObject(skin.getInt("inverseBindMatrices")))
            } else null
            val arr = Array(jointsArr.length()) { ji ->
                val jWorld = getWorld(jointsArr.getInt(ji))
                val out = FloatArray(16)
                if (ibmData != null) {
                    val ibm = FloatArray(16)
                    System.arraycopy(ibmData, ji * 16, ibm, 0, 16)
                    Matrix.multiplyMM(out, 0, jWorld, 0, ibm, 0)
                } else {
                    System.arraycopy(jWorld, 0, out, 0, 16)
                }
                out
            }
            jointMatsCache[skinIdx] = arr
            return arr
        }

        // Temporary staging buffer so we can compute minY accurately across all animated vertices
        val staged = FloatArrayList(65536)
        var minY = Float.POSITIVE_INFINITY

        val rootNodes = gltf.optJSONArray("scenes")?.optJSONObject(gltf.optInt("scene", 0))?.optJSONArray("nodes")
        val nodeOrder = ArrayList<Int>(nodeCount)
        fun collectSubtree(idx: Int) {
            nodeOrder.add(idx)
            val ch = nodes.getJSONObject(idx).optJSONArray("children") ?: return
            for (c in 0 until ch.length()) collectSubtree(ch.getInt(c))
        }
        if (rootNodes != null) {
            for (i in 0 until rootNodes.length()) collectSubtree(rootNodes.getInt(i))
        } else {
            for (i in 0 until nodeCount) nodeOrder.add(i)
        }

        for (ni in nodeOrder) {
            val node = nodes.getJSONObject(ni)
            if (!node.has("mesh")) continue
            val nodeName = node.optString("name", "")
            if (nodeName in opts.excludeNodeNames) continue
            val meshIdx = node.getInt("mesh")
            val mesh = meshes.getJSONObject(meshIdx)
            val meshName = mesh.optString("name", "")
            if (meshName in opts.excludeMeshNames) continue

            val skinIdx = node.optInt("skin", -1)
            val jointMats = if (skinIdx >= 0) getSkinJointMatrices(skinIdx) else null
            val nodeWorld = getWorld(ni)
            val nodeNormMat = normalMatrixFrom(nodeWorld)

            val prims = mesh.getJSONArray("primitives")
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                val mode = prim.optInt("mode", 4)
                if (mode != 4) continue // TRIANGLES only
                val attrs = prim.getJSONObject("attributes")
                if (!attrs.has("POSITION")) continue

                val posAcc = accessors.getJSONObject(attrs.getInt("POSITION"))
                val vertCount = posAcc.getInt("count")
                val positions = readFloatAccessor(bin, bufferViews, posAcc)
                val normals = if (attrs.has("NORMAL")) {
                    readFloatAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("NORMAL")))
                } else null
                val colors = if (attrs.has("COLOR_0")) {
                    val cAcc = accessors.getJSONObject(attrs.getInt("COLOR_0"))
                    if (cAcc.getInt("componentType") == COMP_FLOAT) {
                        readFloatAccessor(bin, bufferViews, cAcc) to typeCount(cAcc.getString("type"))
                    } else null
                } else null
                val joints = if (jointMats != null && attrs.has("JOINTS_0")) {
                    readIntAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("JOINTS_0")))
                } else null
                val weights = if (jointMats != null && attrs.has("WEIGHTS_0")) {
                    readFloatAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("WEIGHTS_0")))
                } else null

                val matIdx = prim.optInt("material", -1)
                val baseColor = resolveMaterialColor(materials, matIdx, opts)
                val indices = if (prim.has("indices")) {
                    readIntAccessor(bin, bufferViews, accessors.getJSONObject(prim.getInt("indices")))
                } else {
                    IntArray(vertCount) { it }
                }

                // Pre-transform/skin vertices once per primitive
                val vPos = FloatArray(vertCount * 3)
                val vNorm = FloatArray(vertCount * 3)
                for (vi in 0 until vertCount) {
                    val px = positions[vi * 3]
                    val py = positions[vi * 3 + 1]
                    val pz = positions[vi * 3 + 2]
                    val nx = normals?.get(vi * 3) ?: 0f
                    val ny = normals?.get(vi * 3 + 1) ?: 1f
                    val nz = normals?.get(vi * 3 + 2) ?: 0f

                    val tx: Float
                    val ty: Float
                    val tz: Float
                    var tnx: Float
                    var tny: Float
                    var tnz: Float

                    if (jointMats != null && joints != null && weights != null) {
                        var sx = 0f; var sy = 0f; var sz = 0f
                        var snx = 0f; var sny = 0f; var snz = 0f
                        var wSum = 0f
                        val jb = vi * 4
                        for (k in 0 until 4) {
                            val wt = weights[jb + k]
                            if (wt <= 0f) continue
                            val ji = joints[jb + k]
                            if (ji !in jointMats.indices) continue
                            val m = jointMats[ji]
                            sx += wt * (m[0] * px + m[4] * py + m[8] * pz + m[12])
                            sy += wt * (m[1] * px + m[5] * py + m[9] * pz + m[13])
                            sz += wt * (m[2] * px + m[6] * py + m[10] * pz + m[14])
                            snx += wt * (m[0] * nx + m[4] * ny + m[8] * nz)
                            sny += wt * (m[1] * nx + m[5] * ny + m[9] * nz)
                            snz += wt * (m[2] * nx + m[6] * ny + m[10] * nz)
                            wSum += wt
                        }
                        if (wSum > 1e-4f) {
                            val invW = 1f / wSum
                            tx = sx * invW; ty = sy * invW; tz = sz * invW
                            tnx = snx * invW; tny = sny * invW; tnz = snz * invW
                        } else {
                            tx = px; ty = py; tz = pz
                            tnx = nx; tny = ny; tnz = nz
                        }
                    } else {
                        tx = nodeWorld[0] * px + nodeWorld[4] * py + nodeWorld[8] * pz + nodeWorld[12]
                        ty = nodeWorld[1] * px + nodeWorld[5] * py + nodeWorld[9] * pz + nodeWorld[13]
                        tz = nodeWorld[2] * px + nodeWorld[6] * py + nodeWorld[10] * pz + nodeWorld[14]
                        tnx = nodeNormMat[0] * nx + nodeNormMat[4] * ny + nodeNormMat[8] * nz
                        tny = nodeNormMat[1] * nx + nodeNormMat[5] * ny + nodeNormMat[9] * nz
                        tnz = nodeNormMat[2] * nx + nodeNormMat[6] * ny + nodeNormMat[10] * nz
                    }
                    val nLen = sqrt(tnx * tnx + tny * tny + tnz * tnz).coerceAtLeast(1e-5f)
                    vPos[vi * 3] = tx
                    vPos[vi * 3 + 1] = ty
                    vPos[vi * 3 + 2] = tz
                    vNorm[vi * 3] = tnx / nLen
                    vNorm[vi * 3 + 1] = tny / nLen
                    vNorm[vi * 3 + 2] = tnz / nLen
                    if (ty < minY) minY = ty
                }

                // Push triangles into staged array
                var ii = 0
                while (ii + 2 < indices.size) {
                    for (k in 0 until 3) {
                        val vi = indices[ii + k]
                        if (vi !in 0 until vertCount) continue
                        var r = baseColor.red
                        var g = baseColor.green
                        var b = baseColor.blue
                        var a = baseColor.alpha
                        if (colors != null) {
                            val (cArr, cCount) = colors
                            val cb = vi * cCount
                            r *= cArr[cb]
                            g *= cArr[cb + 1]
                            b *= cArr[cb + 2]
                            if (cCount >= 4) a *= cArr[cb + 3]
                        }
                        staged.push(
                            vPos[vi * 3], vPos[vi * 3 + 1], vPos[vi * 3 + 2],
                            vNorm[vi * 3], vNorm[vi * 3 + 1], vNorm[vi * 3 + 2],
                            r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a.coerceIn(0f, 1f)
                        )
                    }
                    ii += 3
                }
            }
        }

        if (staged.size == 0) return
        val yShift = if (opts.groundToZeroY && minY.isFinite()) -minY else 0f
        val s = opts.uniformScale

        // Build final world matrix combining optional rootTransform + uniform scale + ground shift
        val pre = FloatArray(16)
        Matrix.setIdentityM(pre, 0)
        Matrix.scaleM(pre, 0, s, s, s)
        Matrix.translateM(pre, 0, 0f, yShift, 0f)
        val finalMat = FloatArray(16)
        if (opts.rootTransform != null) {
            Matrix.multiplyMM(finalMat, 0, opts.rootTransform, 0, pre, 0)
        } else {
            System.arraycopy(pre, 0, finalMat, 0, 16)
        }
        val finalNormMat = normalMatrixFrom(finalMat)

        val arr = staged.data
        var i = 0
        while (i < staged.size) {
            target.pushTransformed(
                finalMat, finalNormMat,
                arr[i], arr[i + 1], arr[i + 2],
                arr[i + 3], arr[i + 4], arr[i + 5],
                arr[i + 6], arr[i + 7], arr[i + 8], arr[i + 9]
            )
            i += 10
        }
    }

    private fun resolveMaterialColor(
        materials: JSONArray?,
        matIdx: Int,
        opts: LoadOptions
    ): Color {
        if (materials == null || matIdx !in 0 until materials.length()) {
            return Color(0.82f, 0.84f, 0.88f, 1f)
        }
        val mat = materials.getJSONObject(matIdx)
        val name = mat.optString("name", "")
        opts.materialOverrides[name]?.let { return it }

        val pbr = mat.optJSONObject("pbrMetallicRoughness")
        val f = pbr?.optJSONArray("baseColorFactor")
        if (f != null && f.length() >= 3) {
            val lr = f.getDouble(0).toFloat()
            val lg = f.getDouble(1).toFloat()
            val lb = f.getDouble(2).toFloat()
            val a = if (f.length() >= 4) f.getDouble(3).toFloat() else 1f
            val boost = opts.brightnessBoost
            return Color(
                red = (linearToSrgb(lr) * boost).coerceIn(0f, 1f),
                green = (linearToSrgb(lg) * boost).coerceIn(0f, 1f),
                blue = (linearToSrgb(lb) * boost).coerceIn(0f, 1f),
                alpha = a.coerceIn(0f, 1f)
            )
        }
        return Color(0.82f, 0.84f, 0.88f, 1f)
    }

    private fun linearToSrgb(c: Float): Float {
        val v = c.coerceIn(0f, 1f)
        return if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.2f) - 0.055f
    }

    private fun findAnimation(anims: JSONArray?, name: String): JSONObject? {
        if (anims == null) return null
        for (i in 0 until anims.length()) {
            val a = anims.getJSONObject(i)
            if (a.optString("name") == name) return a
        }
        return null
    }

    private fun findKeyframeSpan(times: FloatArray, t: Float): Triple<Int, Int, Float> {
        if (times.size == 1 || t <= times[0]) return Triple(0, 0, 0f)
        val last = times.lastIndex
        if (t >= times[last]) return Triple(last, last, 0f)
        for (i in 0 until last) {
            val t0 = times[i]
            val t1 = times[i + 1]
            if (t <= t1) {
                val span = (t1 - t0).coerceAtLeast(1e-6f)
                return Triple(i, i + 1, ((t - t0) / span).coerceIn(0f, 1f))
            }
        }
        return Triple(last, last, 0f)
    }

    private fun copyVec(src: FloatArray, offset: Int, dst: FloatArray, n: Int) {
        for (k in 0 until n) dst[k] = src[offset + k]
    }

    private fun lerpVec(src: FloatArray, o0: Int, o1: Int, f: Float, dst: FloatArray, n: Int) {
        val inv = 1f - f
        for (k in 0 until n) dst[k] = src[o0 + k] * inv + src[o1 + k] * f
    }

    private fun slerpQuat(src: FloatArray, o0: Int, o1: Int, f: Float, dst: FloatArray) {
        var ax = src[o0]; var ay = src[o0 + 1]; var az = src[o0 + 2]; var aw = src[o0 + 3]
        var bx = src[o1]; var by = src[o1 + 1]; var bz = src[o1 + 2]; var bw = src[o1 + 3]
        var dot = ax * bx + ay * by + az * bz + aw * bw
        if (dot < 0f) {
            dot = -dot; bx = -bx; by = -by; bz = -bz; bw = -bw
        }
        if (dot > 0.9995f) {
            val inv = 1f - f
            ax = ax * inv + bx * f; ay = ay * inv + by * f
            az = az * inv + bz * f; aw = aw * inv + bw * f
        } else {
            val theta0 = acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * f
            val sinTheta = sin(theta)
            val sinTheta0 = sin(theta0).coerceAtLeast(1e-6f)
            val s0 = kotlin.math.cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            ax = s0 * ax + s1 * bx; ay = s0 * ay + s1 * by
            az = s0 * az + s1 * bz; aw = s0 * aw + s1 * bw
        }
        val len = sqrt(ax * ax + ay * ay + az * az + aw * aw).coerceAtLeast(1e-6f)
        dst[0] = ax / len; dst[1] = ay / len; dst[2] = az / len; dst[3] = aw / len
    }

    private fun trsMatrix(t: FloatArray, r: FloatArray, s: FloatArray): FloatArray {
        val len = sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2] + r[3] * r[3]).coerceAtLeast(1e-6f)
        val x = r[0] / len; val y = r[1] / len; val z = r[2] / len; val w = r[3] / len
        val sx = s[0]; val sy = s[1]; val sz = s[2]
        return floatArrayOf(
            (1f - 2f * (y * y + z * z)) * sx, 2f * (x * y + z * w) * sx, 2f * (x * z - y * w) * sx, 0f,
            2f * (x * y - z * w) * sy, (1f - 2f * (x * x + z * z)) * sy, 2f * (y * z + x * w) * sy, 0f,
            2f * (x * z + y * w) * sz, 2f * (y * z - x * w) * sz, (1f - 2f * (x * x + y * y)) * sz, 0f,
            t[0], t[1], t[2], 1f
        )
    }

    private fun normalMatrixFrom(m: FloatArray): FloatArray {
        val inv = FloatArray(16)
        val ok = Matrix.invertM(inv, 0, m, 0)
        if (!ok) return FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        val tr = FloatArray(16)
        Matrix.transposeM(tr, 0, inv, 0)
        return tr
    }

    private fun typeCount(type: String): Int = when (type) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4" -> 4
        "MAT4" -> 16
        else -> 1
    }

    private fun compByteSize(comp: Int): Int = when (comp) {
        COMP_BYTE, COMP_UBYTE -> 1
        COMP_SHORT, COMP_USHORT -> 2
        COMP_UINT, COMP_FLOAT -> 4
        else -> 4
    }

    private fun readFloatAccessor(
        bin: ByteArray,
        bufferViews: JSONArray,
        acc: JSONObject
    ): FloatArray {
        val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val nComp = typeCount(acc.getString("type"))
        val comp = acc.getInt("componentType")
        val stride = bv.optInt("byteStride", compByteSize(comp) * nComp)
        val out = FloatArray(count * nComp)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val row = baseOffset + i * stride
            val dst = i * nComp
            for (k in 0 until nComp) {
                val off = row + k * compByteSize(comp)
                out[dst + k] = when (comp) {
                    COMP_FLOAT -> bb.getFloat(off)
                    COMP_UBYTE -> (bb.get(off).toInt() and 0xFF) / 255f
                    COMP_USHORT -> (bb.getShort(off).toInt() and 0xFFFF) / 65535f
                    else -> 0f
                }
            }
        }
        return out
    }

    private fun readIntAccessor(
        bin: ByteArray,
        bufferViews: JSONArray,
        acc: JSONObject
    ): IntArray {
        val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val nComp = typeCount(acc.getString("type"))
        val comp = acc.getInt("componentType")
        val stride = bv.optInt("byteStride", compByteSize(comp) * nComp)
        val out = IntArray(count * nComp)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val row = baseOffset + i * stride
            val dst = i * nComp
            for (k in 0 until nComp) {
                val off = row + k * compByteSize(comp)
                out[dst + k] = when (comp) {
                    COMP_UBYTE -> bb.get(off).toInt() and 0xFF
                    COMP_BYTE -> bb.get(off).toInt()
                    COMP_USHORT -> bb.getShort(off).toInt() and 0xFFFF
                    COMP_SHORT -> bb.getShort(off).toInt()
                    COMP_UINT -> bb.getInt(off)
                    else -> abs(bb.getShort(off).toInt())
                }
            }
        }
        return out
    }

    private class FloatArrayList(initial: Int) {
        var data = FloatArray(initial)
        var size = 0

        fun push(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float,
            r: Float, g: Float, b: Float, a: Float
        ) {
            if (size + 10 > data.size) {
                data = data.copyOf(data.size * 2)
            }
            var i = size
            data[i++] = x; data[i++] = y; data[i++] = z
            data[i++] = nx; data[i++] = ny; data[i++] = nz
            data[i++] = r; data[i++] = g; data[i++] = b; data[i++] = a
            size = i
        }
    }
}
