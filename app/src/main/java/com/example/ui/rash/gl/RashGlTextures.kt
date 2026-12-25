package com.example.ui.rash.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Manages OpenGL ES texture handles for all 3D CGI sprites, panoramic skyboxes,
 * dramatic billboard posters, procedural mipmapped asphalt road texture, and
 * soft radial glow/shadow decals.
 */
internal class RashGlTextures(private val context: Context) {

    private val skyRes = intArrayOf(
        R.drawable.img_sky_manhattan,
        R.drawable.img_sky_canyon,
        R.drawable.img_sky_alpine,
        R.drawable.img_sky_metro,
        R.drawable.img_sky_mesa,
        R.drawable.img_sky_finals
    )
    private val skyTex = IntArray(6)
    private val skinTex = IntArray(7)
    var posterRallyTex = 0
    var posterHighwayTex = 0
    var facadeGlassTex = 0
    var facadeArtDecoTex = 0
    var facadeCyberTex = 0
    var glowTex = 0
    var shadowTex = 0
    var asphaltTex = 0
    var whiteTex = 0

    val aspects = HashMap<Int, Float>()

    fun loadAll() {
        posterRallyTex = loadDrawable(R.drawable.img_poster_rally, maxDim = 384)
        posterHighwayTex = loadDrawable(R.drawable.img_poster_highway, maxDim = 384)
        facadeGlassTex = loadMipmapTexture(R.drawable.img_facade_glass)
        facadeArtDecoTex = loadMipmapTexture(R.drawable.img_facade_artdeco)
        facadeCyberTex = loadMipmapTexture(R.drawable.img_facade_cyber)
        glowTex = createRadialTexture(innerAlpha = 1.0f, power = 2.2f, isDark = false)
        shadowTex = createRadialTexture(innerAlpha = 0.78f, power = 1.8f, isDark = true)
        asphaltTex = createTileableAsphaltTexture()
        whiteTex = createSolidWhiteTexture()
        for (style in 0..6) {
            getSkinTex(style)
        }
    }

    fun getSkyTex(trackIndex: Int): Int {
        val idx = trackIndex.coerceIn(0, skyTex.lastIndex)
        if (skyTex[idx] == 0) {
            skyTex[idx] = loadDrawable(skyRes[idx], maxDim = 1024)
        }
        return skyTex[idx]
    }

    fun getSkinTex(styleId: Int): Int {
        val idx = styleId.coerceIn(0, skinTex.lastIndex)
        if (skinTex[idx] == 0) {
            val bmp = RashSkinTextures.generateAlbedoBitmap(idx, size = 128)
            skinTex[idx] = uploadBitmap(bmp, repeat = true, mipmap = false)
            bmp.recycle()
        }
        return skinTex[idx]
    }

    private fun createSolidWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val id = uploadBitmap(bmp, repeat = false, mipmap = false)
        bmp.recycle()
        return id
    }

    fun aspectOf(texId: Int): Float = aspects[texId] ?: 1.0f

    private fun loadMipmapTexture(resId: Int): Int {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return 0
        val texId = uploadBitmap(bmp, repeat = true, mipmap = true)
        aspects[texId] = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        bmp.recycle()
        return texId
    }

    private fun loadDrawable(resId: Int, maxDim: Int): Int {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        var sample = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxDim * 2) sample *= 2

        val opts = BitmapFactory.Options().apply { inScaled = false; inSampleSize = sample }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return 0
        val texId = uploadBitmap(bmp, repeat = false, mipmap = false)
        aspects[texId] = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        bmp.recycle()
        return texId
    }

    private fun createTileableAsphaltTexture(): Int {
        // 512x512 tileable 4-lane highway strip: u = across road (0..1), v = 18m repeating along Z
        val w = 512
        val h = 512
        val pixels = IntArray(w * h)
        val rng = Random(42)
        val patchW = 64
        val patchH = 64
        val macroNoise = IntArray(patchW * patchH) { rng.nextInt(-10, 11) }

        for (y in 0 until h) {
            val v = y.toFloat() / h.toFloat() // 0..1 repeating every 18m
            val isDash = v in 0.08f..0.38f || v in 0.58f..0.88f
            val isBandEven = v < 0.5f
            val isCurbAlt = ((v * 4f).toInt() % 2 == 0)
            val py = (y / 8) % patchH
            // Subtle transverse tar expansion seam near v=0.02 and v=0.52
            val nearSeam = abs(v - 0.02f) < 0.004f || abs(v - 0.52f) < 0.004f

            for (x in 0 until w) {
                val u = x.toFloat() / w.toFloat() // 0..1 mapping -1.24 .. +1.24
                val nx = (u - 0.5f) * 2.48f
                val ax = abs(nx)
                val px = (x / 8) % patchW
                val macro = macroNoise[py * patchW + px]
                val fine = rng.nextInt(-14, 15)
                val aggregate = macro + fine

                var r: Int
                var g: Int
                var b: Int

                // Subtle crosswalk zebra striping near intersection band (v=0.04..0.07)
                val isCrosswalk = abs(v - 0.055f) < 0.016f && ax < 0.90f
                val isZebraBar = isCrosswalk && ((abs(nx) * 10.5f).toInt() % 2 == 0)

                when {
                    ax >= 1.08f -> {
                        // Clean urban granite sidewalk apron
                        val base = if (isBandEven) 88 else 82
                        r = base + aggregate / 3
                        g = base + 2 + aggregate / 3
                        b = base + 6 + aggregate / 3
                    }
                    ax >= 1.00f -> {
                        // Raised curb shoulder (clean granite/red-white rumble)
                        if (isCurbAlt) {
                            r = 164 + fine / 3; g = 52 + fine / 3; b = 46 + fine / 3
                        } else {
                            r = 212 + fine / 3; g = 214 + fine / 3; b = 218 + fine / 3
                        }
                    }
                    isZebraBar -> {
                        // Slightly weathered white pedestrian crosswalk paint
                        r = 218 + fine / 3; g = 222 + fine / 3; b = 226 + fine / 3
                    }
                    else -> {
                        // Deep rich charcoal urban asphalt with fine stone aggregate
                        val base = if (isBandEven) 36 else 32
                        r = base + aggregate / 2
                        g = base + 2 + aggregate / 2
                        b = base + 6 + aggregate / 2

                        if (nearSeam) {
                            r -= 9; g -= 9; b -= 7
                        }

                        // Darkened polished tire-wear tracks in all 4 lanes (-0.75, -0.25, +0.25, +0.75)
                        val dRut = minOf(
                            abs(nx + 0.75f), abs(nx + 0.25f),
                            abs(nx - 0.25f), abs(nx - 0.75f)
                        )
                        if (dRut < 0.16f) {
                            val darken = ((1f - dRut / 0.16f) * 13f).toInt()
                            r -= darken; g -= darken; b -= darken
                        }

                        // Subtle center crown sheen
                        if (ax < 0.34f) {
                            val shine = ((1f - ax / 0.34f) * 5f).toInt()
                            r += shine; g += shine; b += shine + 2
                        }

                        // Crisp white outer edge lines
                        if (abs(ax - 0.945f) < 0.018f) {
                            r = 226; g = 230; b = 236
                        }
                        // Crisp dashed white lane dividers (-0.5, +0.5)
                        else if (isDash && (abs(nx - 0.5f) < 0.015f || abs(nx + 0.5f) < 0.015f)) {
                            r = 222; g = 226; b = 232
                        }
                        // Iconic NYC double amber/gold centerline
                        else if (abs(ax - 0.028f) < 0.013f) {
                            r = 244; g = 180; b = 42
                        }
                    }
                }

                pixels[y * w + x] = Color.rgb(
                    r.coerceIn(0, 255),
                    g.coerceIn(0, 255),
                    b.coerceIn(0, 255)
                )
            }
        }
        val bmp = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        val id = uploadBitmap(bmp, repeat = true, mipmap = true)
        bmp.recycle()
        return id
    }

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean, mipmap: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (mipmap) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (mipmap) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        return id
    }

    private fun createRadialTexture(innerAlpha: Float, power: Float, isDark: Boolean): Int {
        val size = 48
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val half = (size - 1) * 0.5f
        val rgb = if (isDark) 0 else 255
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x - half) / half
                val dy = (y - half) / half
                val d = sqrt(dx * dx + dy * dy).coerceIn(0f, 1f)
                val a = ((1f - d).pow(power) * innerAlpha * 255f).toInt().coerceIn(0, 255)
                bmp.setPixel(x, y, Color.argb(a, rgb, rgb, rgb))
            }
        }
        val id = uploadBitmap(bmp, repeat = false, mipmap = false)
        bmp.recycle()
        return id
    }
}
