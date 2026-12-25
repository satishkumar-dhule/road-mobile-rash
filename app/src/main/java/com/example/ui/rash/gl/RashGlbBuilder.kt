package com.example.ui.rash.gl

import android.opengl.Matrix
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Khronos glTF 2.0 Binary (.glb) Serializer adapted from open-source jgltf / glTF 2.0 spec patterns.
 * Packages procedural sculpted/subdivided meshes, vertex attributes (POSITION, NORMAL,
 * TEXCOORD_0, COLOR_0), and embedded PNG character skin atlases into spec-compliant `.glb`
 * ByteBuffers for Google Filament `gltfio` PBR rendering.
 */
internal object RashGlbBuilder {

    private const val GLB_MAGIC = 0x46546C67 // "glTF" little-endian
    private const val GLB_VERSION = 2
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"

    data class MeshSource(
        val interleaved9: FloatArray,
        val transform: FloatArray,
        val tintR: Float = 1f,
        val tintG: Float = 1f,
        val tintB: Float = 1f,
        val materialIndex: Int = 0
    )

    data class MaterialDef(
        val name: String,
        val baseColorFactor: FloatArray = floatArrayOf(1f, 1f, 1f, 1f),
        val metallicFactor: Float = 0.1f,
        val roughnessFactor: Float = 0.5f,
        val useSkinTextures: Boolean = false
    )

    fun buildGlb(
        parts: List<MeshSource>,
        materials: List<MaterialDef>,
        skinAlbedoPng: ByteArray,
        skinRoughnessPng: ByteArray
    ): ByteBuffer {
        val bin = ByteArrayOutputStream(128 * 1024)
        val bufferViewsJson = ArrayList<String>()
        val accessorsJson = ArrayList<String>()
        val primitivesJson = ArrayList<String>()

        fun pad4(stream: ByteArrayOutputStream, padByte: Int = 0) {
            while (stream.size() % 4 != 0) stream.write(padByte)
        }

        fun appendFloatArray(arr: FloatArray): Int {
            pad4(bin)
            val offset = bin.size()
            val bb = ByteBuffer.allocate(arr.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (v in arr) bb.putFloat(v)
            bin.write(bb.array())
            val bvIdx = bufferViewsJson.size
            bufferViewsJson.add("""{"buffer":0,"byteOffset":$offset,"byteLength":${arr.size * 4},"target":34962}""")
            return bvIdx
        }

        fun appendIntArray(arr: IntArray): Int {
            pad4(bin)
            val offset = bin.size()
            val bb = ByteBuffer.allocate(arr.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (v in arr) bb.putInt(v)
            bin.write(bb.array())
            val bvIdx = bufferViewsJson.size
            bufferViewsJson.add("""{"buffer":0,"byteOffset":$offset,"byteLength":${arr.size * 4},"target":34963}""")
            return bvIdx
        }

        fun appendPngImage(bytes: ByteArray): Int {
            pad4(bin)
            val offset = bin.size()
            bin.write(bytes)
            val bvIdx = bufferViewsJson.size
            bufferViewsJson.add("""{"buffer":0,"byteOffset":$offset,"byteLength":${bytes.size}}""")
            return bvIdx
        }

        val normMat = FloatArray(16)
        for (part in parts) {
            val vertCount = part.interleaved9.size / 9
            if (vertCount < 3) continue
            val pos = FloatArray(vertCount * 3)
            val norm = FloatArray(vertCount * 3)
            val uv = FloatArray(vertCount * 2)
            val col = FloatArray(vertCount * 3)
            val idx = IntArray(vertCount)

            var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

            Matrix.invertM(normMat, 0, part.transform, 0)
            val m = part.transform
            var s = 0
            for (v in 0 until vertCount) {
                val ox = part.interleaved9[s++]
                val oy = part.interleaved9[s++]
                val oz = part.interleaved9[s++]
                val onx = part.interleaved9[s++]
                val ony = part.interleaved9[s++]
                val onz = part.interleaved9[s++]
                val cr = (part.interleaved9[s++] * part.tintR).coerceIn(0f, 1f)
                val cg = (part.interleaved9[s++] * part.tintG).coerceIn(0f, 1f)
                val cb = (part.interleaved9[s++] * part.tintB).coerceIn(0f, 1f)

                val wx = m[0] * ox + m[4] * oy + m[8] * oz + m[12]
                val wy = m[1] * ox + m[5] * oy + m[9] * oz + m[13]
                val wz = m[2] * ox + m[6] * oy + m[10] * oz + m[14]

                pos[v * 3] = wx; pos[v * 3 + 1] = wy; pos[v * 3 + 2] = wz
                minX = min(minX, wx); minY = min(minY, wy); minZ = min(minZ, wz)
                maxX = max(maxX, wx); maxY = max(maxY, wy); maxZ = max(maxZ, wz)

                val tx = m[0] * onx + m[4] * ony + m[8] * onz
                val ty = m[1] * onx + m[5] * ony + m[9] * onz
                val tz = m[2] * onx + m[6] * ony + m[10] * onz
                val nLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
                norm[v * 3] = tx / nLen
                norm[v * 3 + 1] = ty / nLen
                norm[v * 3 + 2] = tz / nLen

                // Smooth seamless cylindrical/triplanar UV unwrap for character skin atlases
                val angle = (atan2(oz.toDouble(), ox.toDouble()) / (2.0 * PI) + 0.5).toFloat()
                uv[v * 2] = angle.coerceIn(0f, 1f)
                uv[v * 2 + 1] = ((oy + 0.45f) * 1.15f).mod1()

                col[v * 3] = cr
                col[v * 3 + 1] = cg
                col[v * 3 + 2] = cb
                idx[v] = v
            }

            val bvPos = appendFloatArray(pos)
            val bvNorm = appendFloatArray(norm)
            val bvUv = appendFloatArray(uv)
            val bvCol = appendFloatArray(col)
            val bvIdx = appendIntArray(idx)

            val accPos = accessorsJson.size
            accessorsJson.add("""{"bufferView":$bvPos,"componentType":5126,"count":$vertCount,"type":"VEC3","min":[$minX,$minY,$minZ],"max":[$maxX,$maxY,$maxZ]}""")
            val accNorm = accessorsJson.size
            accessorsJson.add("""{"bufferView":$bvNorm,"componentType":5126,"count":$vertCount,"type":"VEC3"}""")
            val accUv = accessorsJson.size
            accessorsJson.add("""{"bufferView":$bvUv,"componentType":5126,"count":$vertCount,"type":"VEC2"}""")
            val accCol = accessorsJson.size
            accessorsJson.add("""{"bufferView":$bvCol,"componentType":5126,"count":$vertCount,"type":"VEC3"}""")
            val accIdx = accessorsJson.size
            accessorsJson.add("""{"bufferView":$bvIdx,"componentType":5125,"count":$vertCount,"type":"SCALAR"}""")

            val matIdx = part.materialIndex.coerceIn(0, (materials.size - 1).coerceAtLeast(0))
            primitivesJson.add(
                """{"attributes":{"POSITION":$accPos,"NORMAL":$accNorm,"TEXCOORD_0":$accUv,"COLOR_0":$accCol},"indices":$accIdx,"material":$matIdx}"""
            )
        }

        val albedoBv = appendPngImage(skinAlbedoPng)
        val roughBv = appendPngImage(skinRoughnessPng)
        pad4(bin, 0)
        val binBytes = bin.toByteArray()

        val matsJson = materials.joinToString(",") { mat ->
            val bf = mat.baseColorFactor
            val pbr = if (mat.useSkinTextures) {
                """{"baseColorFactor":[${bf[0]},${bf[1]},${bf[2]},${bf[3]}],"baseColorTexture":{"index":0},"metallicRoughnessTexture":{"index":1},"metallicFactor":${mat.metallicFactor},"roughnessFactor":${mat.roughnessFactor}}"""
            } else {
                """{"baseColorFactor":[${bf[0]},${bf[1]},${bf[2]},${bf[3]}],"metallicFactor":${mat.metallicFactor},"roughnessFactor":${mat.roughnessFactor}}"""
            }
            """{"name":"${mat.name}","pbrMetallicRoughness":$pbr}"""
        }

        val jsonStr = buildString {
            append("""{"asset":{"version":"2.0","generator":"ApexRash-GlbBuilder"},""")
            append(""" "scene":0,"scenes":[{"nodes":[0]}],""")
            append(""" "nodes":[{"name":"ShowroomRoot","mesh":0}],""")
            append(""" "meshes":[{"name":"OperatorAndSuperbike","primitives":[""")
            append(primitivesJson.joinToString(","))
            append("""]}],""")
            append(""" "materials":[$matsJson],""")
            append(""" "samplers":[{"magFilter":9729,"minFilter":9987,"wrapS":10497,"wrapT":10497}],""")
            append(""" "images":[{"bufferView":$albedoBv,"mimeType":"image/png"},{"bufferView":$roughBv,"mimeType":"image/png"}],""")
            append(""" "textures":[{"sampler":0,"source":0},{"sampler":0,"source":1}],""")
            append(""" "buffers":[{"byteLength":${binBytes.size}}],""")
            append(""" "bufferViews":[${bufferViewsJson.joinToString(",")}],""")
            append(""" "accessors":[${accessorsJson.joinToString(",")}]""")
            append("}")
        }

        val rawJson = jsonStr.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJson.size % 4)) % 4
        val jsonChunkLen = rawJson.size + jsonPad
        val totalLen = 12 + 8 + jsonChunkLen + 8 + binBytes.size

        val out = ByteBuffer.allocateDirect(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(GLB_MAGIC)
        out.putInt(GLB_VERSION)
        out.putInt(totalLen)

        out.putInt(jsonChunkLen)
        out.putInt(CHUNK_JSON)
        out.put(rawJson)
        repeat(jsonPad) { out.put(0x20.toByte()) }

        out.putInt(binBytes.size)
        out.putInt(CHUNK_BIN)
        out.put(binBytes)
        out.flip()
        return out
    }

    private fun Float.mod1(): Float {
        val m = this % 1f
        return if (m < 0f) m + 1f else m
    }
}
