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
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin, zero-dependency glTF 2.0 binary (.glb) loader & real-time skeletal animation
 * engine targeting our interleaved OpenGL ES 2.0 [RashMeshBuilder].
 *
 * Supports:
 * - Uncompressed glTF 2.0 binary chunks (JSON + BIN) with interleaved `byteStride`
 * - Node hierarchy transforms (matrix or TRS quaternion)
 * - Fast pre-parsed [SkinnedGlbAsset] cached in memory for 60 FPS live skeletal animation
 * - Smooth crossfade blending between any two embedded animation clips (LINEAR/STEP + slerp)
 * - Linear blend skinning (4 joints/weights per vertex) for positions & normals
 * - Material `baseColorFactor` (linear -> sRGB) + optional per-material color overrides
 * - Mesh / node exclusion by name (e.g. hiding cyber blade on BUSTED/WRECKED)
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
    private val skinnedCache = ConcurrentHashMap<String, SkinnedGlbAsset>()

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

    class AnimChannelData(
        val nodeIdx: Int,
        val path: Int, // 0=T, 1=R, 2=S
        val isStep: Boolean,
        val times: FloatArray,
        val values: FloatArray
    )

    class AnimClipData(
        val name: String,
        val duration: Float,
        val channels: Array<AnimChannelData>
    )

    class SkinnedPrimData(
        val meshName: String,
        val nodeName: String,
        val materialName: String,
        val baseColorLinear: FloatArray, // r, g, b, a
        val positions: FloatArray,
        val normals: FloatArray,
        val joints: IntArray,
        val weights: FloatArray,
        val indices: IntArray,
        val vertCount: Int
    )

    /** Pre-parsed rigged GLB ready for zero-JSON 60 FPS skeletal evaluation & blending. */
    class SkinnedGlbAsset(
        val nodeCount: Int,
        val parentOf: IntArray,
        val restT: Array<FloatArray>,
        val restR: Array<FloatArray>,
        val restS: Array<FloatArray>,
        val jointNodes: IntArray,
        val inverseBindMatrices: FloatArray, // jointCount * 16
        val prims: Array<SkinnedPrimData>,
        val clips: Map<String, AnimClipData>,
        val restMinY: Float
    ) {
        val jointCount: Int get() = jointNodes.size

        fun clipDuration(name: String): Float = clips[name]?.duration ?: 0.5f

        /** Pre-allocated scratch buffers so per-frame skinning avoids allocations. */
        class Scratch(asset: SkinnedGlbAsset) {
            val t = Array(asset.nodeCount) { FloatArray(3) }
            val r = Array(asset.nodeCount) { FloatArray(4) }
            val s = Array(asset.nodeCount) { FloatArray(3) }
            val worldComputed = BooleanArray(asset.nodeCount)
            val worldMats = Array(asset.nodeCount) { FloatArray(16) }
            val localTmp = FloatArray(16)
            val jointMats = Array(asset.jointCount) { FloatArray(16) }
            val tempQuat = FloatArray(4)
            val tempVec = FloatArray(3)
        }
    }

    fun loadSkinnedAsset(context: Context, assetPath: String): SkinnedGlbAsset? {
        skinnedCache[assetPath]?.let { return it }
        return runCatching {
            val parsed = getOrParseRaw(context, assetPath)
            buildSkinnedAsset(parsed).also { skinnedCache[assetPath] = it }
        }.getOrNull()
    }

    fun appendGlb(
        context: Context,
        assetPath: String,
        target: RashMeshBuilder,
        options: LoadOptions = LoadOptions()
    ): Boolean {
        return runCatching {
            val parsed = getOrParseRaw(context, assetPath)
            emitGlbIntoBuilder(parsed, target, options)
            true
        }.getOrElse { false }
    }

    /**
     * Evaluates a live skeletal pose (with optional smooth crossfade from [prevClip] to [curClip])
     * and writes transformed, lit-ready vertices directly into [target].
     */
    fun appendSkinnedPose(
        asset: SkinnedGlbAsset,
        scratch: SkinnedGlbAsset.Scratch,
        target: RashMeshBuilder,
        curClip: String,
        curTimeSec: Float,
        curLoop: Boolean = true,
        prevClip: String? = null,
        prevTimeSec: Float = 0f,
        prevLoop: Boolean = true,
        blendAlpha: Float = 1f, // 1 = full curClip, 0 = full prevClip
        uniformScale: Float = 1f,
        materialOverrides: Map<String, Color> = emptyMap(),
        excludeMeshNames: Set<String> = emptySet(),
        excludeNodeNames: Set<String> = emptySet(),
        rootTransform: FloatArray? = null,
        brightnessBoost: Float = 1.12f,
        hitFlashWhite: Float = 0f,
        groundToZeroY: Boolean = false
    ) {
        // 1. Reset to rest pose
        for (i in 0 until asset.nodeCount) {
            System.arraycopy(asset.restT[i], 0, scratch.t[i], 0, 3)
            System.arraycopy(asset.restR[i], 0, scratch.r[i], 0, 4)
            System.arraycopy(asset.restS[i], 0, scratch.s[i], 0, 3)
            scratch.worldComputed[i] = false
        }

        // 2. Apply previous clip (base) then crossfade blend into current clip
        val alpha = blendAlpha.coerceIn(0f, 1f)
        if (prevClip != null && alpha < 0.999f) {
            asset.clips[prevClip]?.let { clip ->
                applyClipToPose(clip, prevTimeSec, prevLoop, 1f, scratch)
            }
            asset.clips[curClip]?.let { clip ->
                applyClipToPose(clip, curTimeSec, curLoop, alpha, scratch)
            }
        } else {
            asset.clips[curClip]?.let { clip ->
                applyClipToPose(clip, curTimeSec, curLoop, 1f, scratch)
            }
        }

        // 3. Compute hierarchical world matrices for all joints
        fun getWorld(i: Int): FloatArray {
            if (scratch.worldComputed[i]) return scratch.worldMats[i]
            val l = scratch.localTmp
            trsMatrixInto(scratch.t[i], scratch.r[i], scratch.s[i], l)
            val p = asset.parentOf[i]
            val out = scratch.worldMats[i]
            if (p >= 0) {
                // Save local copy because recursive getWorld(p) reuses localTmp
                val localCopy = l.copyOf()
                Matrix.multiplyMM(out, 0, getWorld(p), 0, localCopy, 0)
            } else {
                System.arraycopy(l, 0, out, 0, 16)
            }
            scratch.worldComputed[i] = true
            return out
        }

        for (ji in 0 until asset.jointCount) {
            val jWorld = getWorld(asset.jointNodes[ji])
            val out = scratch.jointMats[ji]
            val ibmOffset = ji * 16
            // Fast inline multiply jWorld * ibm (no allocation)
            for (col in 0..3) {
                val b0 = asset.inverseBindMatrices[ibmOffset + col * 4]
                val b1 = asset.inverseBindMatrices[ibmOffset + col * 4 + 1]
                val b2 = asset.inverseBindMatrices[ibmOffset + col * 4 + 2]
                val b3 = asset.inverseBindMatrices[ibmOffset + col * 4 + 3]
                out[col * 4] = jWorld[0] * b0 + jWorld[4] * b1 + jWorld[8] * b2 + jWorld[12] * b3
                out[col * 4 + 1] = jWorld[1] * b0 + jWorld[5] * b1 + jWorld[9] * b2 + jWorld[13] * b3
                out[col * 4 + 2] = jWorld[2] * b0 + jWorld[6] * b1 + jWorld[10] * b2 + jWorld[14] * b3
                out[col * 4 + 3] = jWorld[3] * b0 + jWorld[7] * b1 + jWorld[11] * b2 + jWorld[15] * b3
            }
        }

        // Optional root transform combining scale + vertical rest grounding
        val pre = FloatArray(16)
        Matrix.setIdentityM(pre, 0)
        Matrix.scaleM(pre, 0, uniformScale, uniformScale, uniformScale)
        if (groundToZeroY) {
            Matrix.translateM(pre, 0, 0f, -asset.restMinY, 0f)
        }
        val finalMat = FloatArray(16)
        if (rootTransform != null) {
            Matrix.multiplyMM(finalMat, 0, rootTransform, 0, pre, 0)
        } else {
            System.arraycopy(pre, 0, finalMat, 0, 16)
        }
        val finalNormMat = normalMatrixFrom(finalMat)

        // 4. Skin primitives directly into target RashMeshBuilder
        val flash = hitFlashWhite.coerceIn(0f, 1f)
        for (prim in asset.prims) {
            if (prim.meshName in excludeMeshNames || prim.nodeName in excludeNodeNames) continue
            val colOverride = materialOverrides[prim.materialName]
            var r = if (colOverride != null) colOverride.red else (linearToSrgb(prim.baseColorLinear[0]) * brightnessBoost).coerceIn(0f, 1f)
            var g = if (colOverride != null) colOverride.green else (linearToSrgb(prim.baseColorLinear[1]) * brightnessBoost).coerceIn(0f, 1f)
            var b = if (colOverride != null) colOverride.blue else (linearToSrgb(prim.baseColorLinear[2]) * brightnessBoost).coerceIn(0f, 1f)
            val a = if (colOverride != null) colOverride.alpha else prim.baseColorLinear[3].coerceIn(0f, 1f)
            if (flash > 0.01f) {
                r = r + (1f - r) * flash
                g = g + (0.35f - g) * flash
                b = b + (0.35f - b) * flash
            }

            val vPos = FloatArray(prim.vertCount * 3)
            val vNorm = FloatArray(prim.vertCount * 3)
            val jm = scratch.jointMats
            for (vi in 0 until prim.vertCount) {
                val pb = vi * 3
                val px = prim.positions[pb]
                val py = prim.positions[pb + 1]
                val pz = prim.positions[pb + 2]
                val nx = prim.normals[pb]
                val ny = prim.normals[pb + 1]
                val nz = prim.normals[pb + 2]

                val jb = vi * 4
                var sx = 0f; var sy = 0f; var sz = 0f
                var snx = 0f; var sny = 0f; var snz = 0f
                var wSum = 0f
                for (k in 0..3) {
                    val wt = prim.weights[jb + k]
                    if (wt <= 0f) continue
                    val ji = prim.joints[jb + k]
                    if (ji !in jm.indices) continue
                    val m = jm[ji]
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
                    sx *= invW; sy *= invW; sz *= invW
                    snx *= invW; sny *= invW; snz *= invW
                } else {
                    sx = px; sy = py; sz = pz
                    snx = nx; sny = ny; snz = nz
                }
                // Apply root transform directly
                val wx = finalMat[0] * sx + finalMat[4] * sy + finalMat[8] * sz + finalMat[12]
                val wy = finalMat[1] * sx + finalMat[5] * sy + finalMat[9] * sz + finalMat[13]
                val wz = finalMat[2] * sx + finalMat[6] * sy + finalMat[10] * sz + finalMat[14]
                var wnx = finalNormMat[0] * snx + finalNormMat[4] * sny + finalNormMat[8] * snz
                var wny = finalNormMat[1] * snx + finalNormMat[5] * sny + finalNormMat[9] * snz
                var wnz = finalNormMat[2] * snx + finalNormMat[6] * sny + finalNormMat[10] * snz
                val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
                vPos[pb] = wx; vPos[pb + 1] = wy; vPos[pb + 2] = wz
                vNorm[pb] = wnx / nLen; vNorm[pb + 1] = wny / nLen; vNorm[pb + 2] = wnz / nLen
            }

            val idxs = prim.indices
            var ii = 0
            while (ii + 2 < idxs.size) {
                val i0 = idxs[ii] * 3
                val i1 = idxs[ii + 1] * 3
                val i2 = idxs[ii + 2] * 3
                target.pushVertex(vPos[i0], vPos[i0 + 1], vPos[i0 + 2], vNorm[i0], vNorm[i0 + 1], vNorm[i0 + 2], r, g, b, a)
                target.pushVertex(vPos[i1], vPos[i1 + 1], vPos[i1 + 2], vNorm[i1], vNorm[i1 + 1], vNorm[i1 + 2], r, g, b, a)
                target.pushVertex(vPos[i2], vPos[i2 + 1], vPos[i2 + 2], vNorm[i2], vNorm[i2 + 1], vNorm[i2 + 2], r, g, b, a)
                ii += 3
            }
        }
    }

    private fun applyClipToPose(
        clip: AnimClipData,
        rawTimeSec: Float,
        loop: Boolean,
        weight: Float,
        scratch: SkinnedGlbAsset.Scratch
    ) {
        val dur = clip.duration.coerceAtLeast(1e-4f)
        val t = if (loop) {
            val m = rawTimeSec % dur
            if (m < 0f) m + dur else m
        } else {
            rawTimeSec.coerceIn(0f, dur)
        }
        for (ch in clip.channels) {
            val times = ch.times
            if (times.isEmpty()) continue
            val (i0, i1, frac) = findKeyframeSpan(times, t)
            val useStep = ch.isStep || i0 == i1
            when (ch.path) {
                0 -> { // translation
                    val tv = scratch.tempVec
                    if (useStep) copyVec(ch.values, i0 * 3, tv, 3)
                    else lerpVec(ch.values, i0 * 3, i1 * 3, frac, tv, 3)
                    val dst = scratch.t[ch.nodeIdx]
                    if (weight >= 0.999f) {
                        dst[0] = tv[0]; dst[1] = tv[1]; dst[2] = tv[2]
                    } else {
                        val inv = 1f - weight
                        dst[0] = dst[0] * inv + tv[0] * weight
                        dst[1] = dst[1] * inv + tv[1] * weight
                        dst[2] = dst[2] * inv + tv[2] * weight
                    }
                }
                2 -> { // scale
                    val sv = scratch.tempVec
                    if (useStep) copyVec(ch.values, i0 * 3, sv, 3)
                    else lerpVec(ch.values, i0 * 3, i1 * 3, frac, sv, 3)
                    val dst = scratch.s[ch.nodeIdx]
                    if (weight >= 0.999f) {
                        dst[0] = sv[0]; dst[1] = sv[1]; dst[2] = sv[2]
                    } else {
                        val inv = 1f - weight
                        dst[0] = dst[0] * inv + sv[0] * weight
                        dst[1] = dst[1] * inv + sv[1] * weight
                        dst[2] = dst[2] * inv + sv[2] * weight
                    }
                }
                1 -> { // rotation quaternion
                    val rq = scratch.tempQuat
                    if (useStep) copyVec(ch.values, i0 * 4, rq, 4)
                    else slerpQuat(ch.values, i0 * 4, i1 * 4, frac, rq)
                    val dst = scratch.r[ch.nodeIdx]
                    if (weight >= 0.999f) {
                        dst[0] = rq[0]; dst[1] = rq[1]; dst[2] = rq[2]; dst[3] = rq[3]
                    } else {
                        slerpPair(dst, rq, weight, dst)
                    }
                }
            }
        }
    }

    private fun getOrParseRaw(context: Context, assetPath: String): ParsedGlb =
        rawCache.getOrPut(assetPath) {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            parseGlbBytes(bytes)
        }

    private fun buildSkinnedAsset(parsed: ParsedGlb): SkinnedGlbAsset {
        val gltf = parsed.gltf
        val bin = parsed.bin
        val nodes = gltf.getJSONArray("nodes")
        val meshes = gltf.getJSONArray("meshes")
        val materials = gltf.optJSONArray("materials")
        val accessors = gltf.getJSONArray("accessors")
        val bufferViews = gltf.getJSONArray("bufferViews")
        val skins = gltf.getJSONArray("skins")
        val skin = skins.getJSONObject(0)

        val nodeCount = nodes.length()
        val restT = Array(nodeCount) { FloatArray(3) }
        val restR = Array(nodeCount) { floatArrayOf(0f, 0f, 0f, 1f) }
        val restS = Array(nodeCount) { floatArrayOf(1f, 1f, 1f) }
        val parentOf = IntArray(nodeCount) { -1 }

        for (i in 0 until nodeCount) {
            val n = nodes.getJSONObject(i)
            n.optJSONArray("translation")?.let { a ->
                restT[i][0] = a.getDouble(0).toFloat()
                restT[i][1] = a.getDouble(1).toFloat()
                restT[i][2] = a.getDouble(2).toFloat()
            }
            n.optJSONArray("rotation")?.let { a ->
                restR[i][0] = a.getDouble(0).toFloat()
                restR[i][1] = a.getDouble(1).toFloat()
                restR[i][2] = a.getDouble(2).toFloat()
                restR[i][3] = a.getDouble(3).toFloat()
            }
            n.optJSONArray("scale")?.let { a ->
                restS[i][0] = a.getDouble(0).toFloat()
                restS[i][1] = a.getDouble(1).toFloat()
                restS[i][2] = a.getDouble(2).toFloat()
            }
            n.optJSONArray("children")?.let { ch ->
                for (c in 0 until ch.length()) {
                    val ci = ch.getInt(c)
                    if (ci in 0 until nodeCount) parentOf[ci] = i
                }
            }
        }

        val jointsArr = skin.getJSONArray("joints")
        val jointNodes = IntArray(jointsArr.length()) { jointsArr.getInt(it) }
        val ibmData = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(skin.getInt("inverseBindMatrices")))

        val primList = ArrayList<SkinnedPrimData>()
        var minY = Float.POSITIVE_INFINITY
        for (ni in 0 until nodeCount) {
            val node = nodes.getJSONObject(ni)
            if (!node.has("mesh")) continue
            val nodeName = node.optString("name", "")
            val mesh = meshes.getJSONObject(node.getInt("mesh"))
            val meshName = mesh.optString("name", "")
            val prims = mesh.getJSONArray("primitives")
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                if (prim.optInt("mode", 4) != 4) continue
                val attrs = prim.getJSONObject("attributes")
                if (!attrs.has("POSITION") || !attrs.has("JOINTS_0") || !attrs.has("WEIGHTS_0")) continue
                val posAcc = accessors.getJSONObject(attrs.getInt("POSITION"))
                val vertCount = posAcc.getInt("count")
                val positions = readFloatAccessor(bin, bufferViews, posAcc)
                for (v in 0 until vertCount) {
                    val y = positions[v * 3 + 1]
                    if (y < minY) minY = y
                }
                val normals = if (attrs.has("NORMAL")) {
                    readFloatAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("NORMAL")))
                } else {
                    FloatArray(vertCount * 3) { if (it % 3 == 1) 1f else 0f }
                }
                val joints = readIntAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("JOINTS_0")))
                val weights = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(attrs.getInt("WEIGHTS_0")))
                val indices = if (prim.has("indices")) {
                    readIntAccessor(bin, bufferViews, accessors.getJSONObject(prim.getInt("indices")))
                } else {
                    IntArray(vertCount) { it }
                }
                val matIdx = prim.optInt("material", -1)
                var matName = ""
                val colLin = floatArrayOf(0.8f, 0.8f, 0.8f, 1f)
                if (materials != null && matIdx in 0 until materials.length()) {
                    val mat = materials.getJSONObject(matIdx)
                    matName = mat.optString("name", "")
                    mat.optJSONObject("pbrMetallicRoughness")?.optJSONArray("baseColorFactor")?.let { f ->
                        colLin[0] = f.getDouble(0).toFloat()
                        colLin[1] = f.getDouble(1).toFloat()
                        colLin[2] = f.getDouble(2).toFloat()
                        colLin[3] = if (f.length() >= 4) f.getDouble(3).toFloat() else 1f
                    }
                }
                primList.add(
                    SkinnedPrimData(
                        meshName = meshName,
                        nodeName = nodeName,
                        materialName = matName,
                        baseColorLinear = colLin,
                        positions = positions,
                        normals = normals,
                        joints = joints,
                        weights = weights,
                        indices = indices,
                        vertCount = vertCount
                    )
                )
            }
        }

        val clipMap = HashMap<String, AnimClipData>()
        gltf.optJSONArray("animations")?.let { anims ->
            for (ai in 0 until anims.length()) {
                val a = anims.getJSONObject(ai)
                val name = a.optString("name", "clip_$ai")
                val samplers = a.getJSONArray("samplers")
                val channels = a.getJSONArray("channels")
                val chList = ArrayList<AnimChannelData>(channels.length())
                var maxDur = 0f
                for (ci in 0 until channels.length()) {
                    val ch = channels.getJSONObject(ci)
                    val targetObj = ch.getJSONObject("target")
                    val nodeIdx = targetObj.optInt("node", -1)
                    if (nodeIdx !in 0 until nodeCount) continue
                    val pathInt = when (targetObj.optString("path")) {
                        "translation" -> 0
                        "rotation" -> 1
                        "scale" -> 2
                        else -> continue
                    }
                    val sp = samplers.getJSONObject(ch.getInt("sampler"))
                    val isStep = sp.optString("interpolation", "LINEAR") == "STEP"
                    val times = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(sp.getInt("input")))
                    val vals = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(sp.getInt("output")))
                    if (times.isNotEmpty() && times.last() > maxDur) maxDur = times.last()
                    chList.add(AnimChannelData(nodeIdx, pathInt, isStep, times, vals))
                }
                clipMap[name] = AnimClipData(name, maxDur.coerceAtLeast(0.05f), chList.toTypedArray())
            }
        }

        return SkinnedGlbAsset(
            nodeCount = nodeCount,
            parentOf = parentOf,
            restT = restT,
            restR = restR,
            restS = restS,
            jointNodes = jointNodes,
            inverseBindMatrices = ibmData,
            prims = primList.toTypedArray(),
            clips = clipMap,
            restMinY = if (minY.isFinite()) minY else 0f
        )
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
                else -> bb.position(bb.position() + chunkLen)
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

        if (opts.animationName != null) {
            val clip = findAnimation(gltf.optJSONArray("animations"), opts.animationName)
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
                    val times = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(sp.getInt("input")))
                    val vals = readFloatAccessor(bin, bufferViews, accessors.getJSONObject(sp.getInt("output")))
                    if (times.isEmpty() || vals.isEmpty()) continue
                    val dur = times.last()
                    val t = if (dur > 0f) dur * tNorm else 0f
                    val (i0, i1, frac) = findKeyframeSpan(times, t)
                    val useStep = interp == "STEP" || i0 == i1
                    when (path) {
                        "translation" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) copyVec(vals, i0 * 3, localT[nodeIdx], 3)
                            else lerpVec(vals, i0 * 3, i1 * 3, frac, localT[nodeIdx], 3)
                        }
                        "scale" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) copyVec(vals, i0 * 3, localS[nodeIdx], 3)
                            else lerpVec(vals, i0 * 3, i1 * 3, frac, localS[nodeIdx], 3)
                        }
                        "rotation" -> {
                            localMatOverride[nodeIdx] = null
                            if (useStep) copyVec(vals, i0 * 4, localR[nodeIdx], 4)
                            else slerpQuat(vals, i0 * 4, i1 * 4, frac, localR[nodeIdx])
                        }
                    }
                }
            }
        }

        val worldMats = arrayOfNulls<FloatArray>(nodeCount)
        fun getWorld(i: Int): FloatArray {
            worldMats[i]?.let { return it }
            val local = localMatOverride[i] ?: FloatArray(16).also { trsMatrixInto(localT[i], localR[i], localS[i], it) }
            val p = parentOf[i]
            val out = if (p >= 0) {
                FloatArray(16).also { Matrix.multiplyMM(it, 0, getWorld(p), 0, local, 0) }
            } else {
                local.copyOf()
            }
            worldMats[i] = out
            return out
        }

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
            val mesh = meshes.getJSONObject(node.getInt("mesh"))
            val meshName = mesh.optString("name", "")
            if (meshName in opts.excludeMeshNames) continue

            val skinIdx = node.optInt("skin", -1)
            val jointMats = if (skinIdx >= 0) getSkinJointMatrices(skinIdx) else null
            val nodeWorld = getWorld(ni)
            val nodeNormMat = normalMatrixFrom(nodeWorld)

            val prims = mesh.getJSONArray("primitives")
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                if (prim.optInt("mode", 4) != 4) continue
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

                val baseColor = resolveMaterialColor(materials, prim.optInt("material", -1), opts)
                val indices = if (prim.has("indices")) {
                    readIntAccessor(bin, bufferViews, accessors.getJSONObject(prim.getInt("indices")))
                } else {
                    IntArray(vertCount) { it }
                }

                val vPos = FloatArray(vertCount * 3)
                val vNorm = FloatArray(vertCount * 3)
                for (vi in 0 until vertCount) {
                    val px = positions[vi * 3]; val py = positions[vi * 3 + 1]; val pz = positions[vi * 3 + 2]
                    val nx = normals?.get(vi * 3) ?: 0f
                    val ny = normals?.get(vi * 3 + 1) ?: 1f
                    val nz = normals?.get(vi * 3 + 2) ?: 0f

                    val tx: Float; val ty: Float; val tz: Float
                    var tnx: Float; var tny: Float; var tnz: Float
                    if (jointMats != null && joints != null && weights != null) {
                        var sx = 0f; var sy = 0f; var sz = 0f
                        var snx = 0f; var sny = 0f; var snz = 0f
                        var wSum = 0f
                        val jb = vi * 4
                        for (k in 0..3) {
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
                            tx = px; ty = py; tz = pz; tnx = nx; tny = ny; tnz = nz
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
                    vPos[vi * 3] = tx; vPos[vi * 3 + 1] = ty; vPos[vi * 3 + 2] = tz
                    vNorm[vi * 3] = tnx / nLen; vNorm[vi * 3 + 1] = tny / nLen; vNorm[vi * 3 + 2] = tnz / nLen
                    if (ty < minY) minY = ty
                }

                var ii = 0
                while (ii + 2 < indices.size) {
                    for (k in 0..2) {
                        val vi = indices[ii + k]
                        if (vi !in 0 until vertCount) continue
                        var r = baseColor.red; var g = baseColor.green; var b = baseColor.blue; var a = baseColor.alpha
                        if (colors != null) {
                            val (cArr, cCount) = colors
                            val cb = vi * cCount
                            r *= cArr[cb]; g *= cArr[cb + 1]; b *= cArr[cb + 2]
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
        // Binary search for fast 60 FPS keyframe lookup
        var lo = 0
        var hi = last
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (times[mid] <= t) lo = mid else hi = mid
        }
        val span = (times[hi] - times[lo]).coerceAtLeast(1e-6f)
        return Triple(lo, hi, ((t - times[lo]) / span).coerceIn(0f, 1f))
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
            val s0 = cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            ax = s0 * ax + s1 * bx; ay = s0 * ay + s1 * by
            az = s0 * az + s1 * bz; aw = s0 * aw + s1 * bw
        }
        val len = sqrt(ax * ax + ay * ay + az * az + aw * aw).coerceAtLeast(1e-6f)
        dst[0] = ax / len; dst[1] = ay / len; dst[2] = az / len; dst[3] = aw / len
    }

    private fun slerpPair(a: FloatArray, b: FloatArray, f: Float, dst: FloatArray) {
        var ax = a[0]; var ay = a[1]; var az = a[2]; var aw = a[3]
        var bx = b[0]; var by = b[1]; var bz = b[2]; var bw = b[3]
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
            val s0 = cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            ax = s0 * ax + s1 * bx; ay = s0 * ay + s1 * by
            az = s0 * az + s1 * bz; aw = s0 * aw + s1 * bw
        }
        val len = sqrt(ax * ax + ay * ay + az * az + aw * aw).coerceAtLeast(1e-6f)
        dst[0] = ax / len; dst[1] = ay / len; dst[2] = az / len; dst[3] = aw / len
    }

    private fun trsMatrixInto(t: FloatArray, r: FloatArray, s: FloatArray, out: FloatArray) {
        val len = sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2] + r[3] * r[3]).coerceAtLeast(1e-6f)
        val x = r[0] / len; val y = r[1] / len; val z = r[2] / len; val w = r[3] / len
        val sx = s[0]; val sy = s[1]; val sz = s[2]
        out[0] = (1f - 2f * (y * y + z * z)) * sx; out[1] = 2f * (x * y + z * w) * sx; out[2] = 2f * (x * z - y * w) * sx; out[3] = 0f
        out[4] = 2f * (x * y - z * w) * sy; out[5] = (1f - 2f * (x * x + z * z)) * sy; out[6] = 2f * (y * z + x * w) * sy; out[7] = 0f
        out[8] = 2f * (x * z + y * w) * sz; out[9] = 2f * (y * z - x * w) * sz; out[10] = (1f - 2f * (x * x + y * y)) * sz; out[11] = 0f
        out[12] = t[0]; out[13] = t[1]; out[14] = t[2]; out[15] = 1f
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
