package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Procedural mipmapped OpenGL texture generators (zero external PNG assets).
 */
object GlTextures {

    /**
     * 1024x1024 repeating 4-lane asphalt highway texture featuring:
     * - Aggregate mineral grain noise
     * - Subtle darker twin tire-wear tracks down the center of each lane
     * - Concrete outer shoulder strips with expansion seams
     * - Solid crisp white outer shoulder lines
     * - Dashed white lane dividers & double-yellow center divider
     */
    fun createAsphaltTexture(): Int {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Ultra-clean matte slate blue-gray road (#6D7A86 after sRGB->linear + ACES) with high uniform roughness alpha (242)
        c.drawColor(Color.argb(242, 124, 136, 148))

        // Narrow clean warm-pale outer curb strip (#D2CFC3)
        val shoulderW = size * 0.056f
        p.color = Color.argb(248, 210, 206, 194)
        c.drawRect(0f, 0f, shoulderW, size.toFloat(), p)
        c.drawRect(size - shoulderW, 0f, size.toFloat(), size.toFloat(), p)

        // Subtle soft bevel line separating outer curb strip from road slate
        p.color = Color.argb(28, 48, 60, 74)
        c.drawRect(shoulderW, 0f, shoulderW + 5f, size.toFloat(), p)
        c.drawRect(size - shoulderW - 5f, 0f, size - shoulderW, size.toFloat(), p)

        // Asphalt playable span
        val roadLeft = shoulderW
        val roadRight = size - shoulderW
        val roadW = roadRight - roadLeft
        val laneW = roadW / 4f

        // Ultra-subtle satin smoothness so road reads buttery Blender-clean
        val rng = Random(42)
        for (i in 0 until 900) {
            val gx = roadLeft + rng.nextFloat() * roadW
            val gy = rng.nextFloat() * size
            val bright = rng.nextBoolean()
            val alpha = 3 + rng.nextInt(5)
            p.color = if (bright) Color.argb(alpha, 216, 226, 234) else Color.argb(alpha, 72, 84, 98)
            val dot = 1.1f + rng.nextFloat() * 1.2f
            c.drawRect(gx, gy, gx + dot, gy + dot, p)
        }

        // Solid warm amber-yellow left edge line (#EBB94E) — crisp matte paint
        p.color = Color.argb(254, 240, 192, 84)
        c.drawRect(roadLeft + 10f, 0f, roadLeft + 26f, size.toFloat(), p)

        // Solid crisp warm-white right edge line (#F4F2EC) — crisp matte paint
        p.color = Color.argb(254, 246, 244, 238)
        c.drawRect(roadRight - 26f, 0f, roadRight - 10f, size.toFloat(), p)

        // Clean crisp dashed warm-white lane dividers across ALL 3 interior lane boundaries
        p.color = Color.argb(250, 244, 242, 236)
        for (laneIdx in 1..3) {
            val dx = roadLeft + laneW * laneIdx
            val phaseShift = if (laneIdx == 2) 52 else 0
            var y = 18 + phaseShift
            while (y < size) {
                val yEnd = (y + 88).coerceAtMost(size)
                c.drawRect(dx - 6f, y.toFloat(), dx + 6f, yEnd.toFloat(), p)
                y += 170
            }
        }

        return uploadTexture(bmp, repeat = true, mipmaps = true)
    }

    /** Soft elliptical ambient occlusion contact shadow blob under every sedan. */
    fun createContactShadowTexture(): Int {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val grad = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.48f,
            intArrayOf(Color.argb(205, 8, 10, 14), Color.argb(140, 10, 12, 16), Color.argb(40, 10, 12, 16), Color.TRANSPARENT),
            floatArrayOf(0.0f, 0.52f, 0.78f, 1.0f),
            Shader.TileMode.CLAMP
        )
        p.shader = grad
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return uploadTexture(bmp, repeat = false, mipmaps = false)
    }

    /** Crisp vintage black California-style license plate ("CAL 009") with thin white border. */
    fun createLicensePlateTexture(plateText: String = "CAL 009"): Int {
        val w = 256
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Matte deep charcoal-black plate backing
        c.drawColor(Color.rgb(20, 22, 26))

        // Crisp thin white inner border frame
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(236, 236, 232)
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 10f, 10f, p)
        p.style = Paint.Style.FILL

        // Sharp centered plate letters
        p.color = Color.rgb(246, 246, 242)
        p.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        p.textSize = 48f
        p.textAlign = Paint.Align.CENTER
        p.letterSpacing = 0.06f
        val fm = p.fontMetrics
        val cy = h * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText(plateText, w * 0.5f, cy, p)

        return uploadTexture(bmp, repeat = false, mipmaps = true)
    }

    /** Soft additive bloom halo sprite for brake lights, amber blinkers, headlights, and sparks. */
    fun createBloomGlowTexture(): Int {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val grad = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(Color.argb(255, 255, 255, 255), Color.argb(140, 255, 255, 255), Color.argb(32, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0.0f, 0.25f, 0.62f, 1.0f),
            Shader.TileMode.CLAMP
        )
        p.shader = grad
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.5f, p)
        return uploadTexture(bmp, repeat = false, mipmaps = false)
    }

    /** Draws an authentic crisp green interstate Exit Sign panel onto a 512x160 Bitmap. */
    fun createOrUpdateExitSignTexture(
        existingTexId: Int,
        exitNumber: String,
        exitName: String,
        distM: Int,
        isRightSide: Boolean
    ): Int {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Authentic FHWA interstate green gradient
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(18, 128, 82), Color.rgb(10, 96, 60),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 14f, 14f, p)
        p.shader = null

        // Crisp reflective white inner border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = Color.WHITE
        c.drawRoundRect(RectF(9f, 9f, w - 9f, h - 9f), 10f, 10f, p)
        p.style = Paint.Style.FILL

        // Yellow EXIT tab top-right / top-left
        val tabW = 138f
        val tabX = if (isRightSide) w - tabW - 22f else 22f
        p.color = Color.rgb(250, 204, 21)
        c.drawRoundRect(RectF(tabX, 20f, tabX + tabW, 60f), 6f, 6f, p)
        p.color = Color.rgb(18, 22, 24)
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 27f
        p.textAlign = Paint.Align.CENTER
        c.drawText("EXIT $exitNumber", tabX + tabW * 0.5f, 49f, p)

        // Large bold exit name
        p.color = Color.WHITE
        p.textSize = 36f
        p.textAlign = Paint.Align.LEFT
        val cleanName = exitName.take(18)
        c.drawText(cleanName, 28f, 92f, p)

        // Bottom distance + bold highway arrow
        p.color = Color.rgb(218, 250, 229)
        p.textSize = 26f
        val distLabel = if (distM > 0) "${distM} M  •  ${if (isRightSide) "RIGHT LANE" else "LEFT LANE"}" else "EXIT NOW"
        c.drawText(distLabel, 28f, 134f, p)

        // Bold diagonal downward ramp arrow
        val ax = if (isRightSide) w - 66f else 66f
        val ay = 108f
        val dir = if (isRightSide) 1f else -1f
        val arrow = Path().apply {
            moveTo(ax - dir * 18f, ay - 22f)
            lineTo(ax + dir * 14f, ay + 10f)
            lineTo(ax + dir * 26f, ay - 2f)
            lineTo(ax + dir * 26f, ay + 28f)
            lineTo(ax - dir * 4f, ay + 28f)
            lineTo(ax + dir * 6f, ay + 18f)
            lineTo(ax - dir * 26f, ay - 14f)
            close()
        }
        p.color = Color.rgb(250, 204, 21)
        c.drawPath(arrow, p)

        if (existingTexId != 0) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, existingTexId)
            GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, bmp)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            bmp.recycle()
            return existingTexId
        }
        return uploadTexture(bmp, repeat = false, mipmaps = true)
    }

    /**
     * Equirectangular golden-hour sunset sky dome & PMREM reflection map (1024x512).
     * Shared by both the sky dome shader (zero per-pixel FBM cost!) and glossy clearcoat car-paint reflections.
     */
    fun createSkyEnvMapTexture(): Int {
        val w = 1024
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Clean bright daylight sky dome: soft cerulean zenith -> airy sky blue -> warm ivory horizon -> sage bounce
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.rgb(92, 152, 208),   // Clear cerulean zenith
                Color.rgb(138, 186, 224),  // Crisp mid-sky blue
                Color.rgb(198, 222, 238),  // Soft daylight horizon mist
                Color.rgb(236, 240, 234),  // Warm clean ivory horizon band
                Color.rgb(154, 168, 128),  // Soft sunlit sage hillside bounce
                Color.rgb(109, 122, 134)   // Clean slate road bounce
            ),
            floatArrayOf(0.0f, 0.24f, 0.42f, 0.50f, 0.58f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Clean high-angle warm-white solar glow aligned diagonally left-front
        val sunX = w * 0.16f
        val sunY = h * 0.26f
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, w * 0.24f,
                intArrayOf(
                    Color.argb(245, 255, 253, 244),
                    Color.argb(125, 255, 246, 222),
                    Color.argb(30, 236, 242, 248),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.22f, 0.58f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(sx - w * 0.26f, sunY - h * 0.22f, sx + w * 0.26f, sunY + h * 0.20f), p)
        }
        p.shader = null

        // Crisp airy soft-white daylight cumulus clouds for clean satin roof reflections
        val rng = Random(107)
        for (layer in 0..1) {
            val count = if (layer == 0) 16 else 22
            for (i in 0 until count) {
                val cx = (i.toFloat() / count) * w + (rng.nextFloat() - 0.5f) * 52f
                val cy = if (layer == 0) (108f + rng.nextFloat() * 72f) else (162f + rng.nextFloat() * 58f)
                val rx = (48f + rng.nextFloat() * 82f) * (if (layer == 0) 1.2f else 0.90f)
                val ry = (12f + rng.nextFloat() * 18f) * (if (layer == 0) 1.1f else 0.78f)
                for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
                    val wx = cx + wrapShift
                    if (wx + rx < 0f || wx - rx > w) continue
                    p.color = Color.argb(if (layer == 0) 92 else 112, 248, 250, 252)
                    c.drawOval(RectF(wx - rx, cy - ry, wx + rx, cy + ry), p)
                    p.color = Color.argb(if (layer == 0) 58 else 72, 198, 214, 228)
                    c.drawOval(RectF(wx - rx * 0.85f, cy + ry * 0.14f, wx + rx * 0.85f, cy + ry * 0.88f), p)
                }
            }
        }

        // Crisp warm-white solar core
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, 56f,
                intArrayOf(
                    Color.rgb(255, 254, 248),
                    Color.argb(215, 255, 246, 218),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.24f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sunY, 56f, p)
        }
        p.shader = null

        return uploadTexture(bmp, repeat = true, mipmaps = true)
    }

    /**
     * Comedic floating 3D icon badge rendered directly above Petty Blocker or Baited sedans.
     */
    fun createDriverCueTexture(isBaited: Boolean): Int {
        val w = 256
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Pill speech bubble with bottom pointer triangle
        val bgCol = if (isBaited) Color.argb(235, 8, 51, 68) else Color.argb(238, 69, 26, 3)
        val borderCol = if (isBaited) Color.rgb(34, 211, 238) else Color.rgb(251, 191, 36)

        val tail = Path().apply {
            moveTo(w * 0.44f, 68f)
            lineTo(w * 0.50f, 92f)
            lineTo(w * 0.56f, 68f)
            close()
        }
        p.color = borderCol
        c.drawPath(tail, p)
        c.drawRoundRect(RectF(8f, 6f, w - 8f, 74f), 20f, 20f, p)

        p.color = bgCol
        c.drawRoundRect(RectF(13f, 11f, w - 13f, 69f), 16f, 16f, p)

        // Angry / shocked stylized driver face icon on left
        val fx = 42f
        val fy = 40f
        p.color = Color.rgb(245, 202, 166)
        c.drawCircle(fx, fy, 17f, p)
        p.color = Color.rgb(24, 24, 28)
        p.strokeWidth = 3.5f
        if (isBaited) {
            c.drawCircle(fx - 6f, fy - 2f, 3.2f, p)
            c.drawCircle(fx + 6f, fy - 2f, 3.2f, p)
            p.style = Paint.Style.STROKE
            c.drawCircle(fx, fy + 8f, 4.2f, p)
            p.style = Paint.Style.FILL
        } else {
            // Slanted angry eyebrows + gritted frown
            c.drawLine(fx - 10f, fy - 8f, fx - 2f, fy - 3f, p)
            c.drawLine(fx + 10f, fy - 8f, fx + 2f, fy - 3f, p)
            c.drawLine(fx - 7f, fy + 8f, fx + 7f, fy + 6f, p)
        }

        // Bold crisp label
        p.color = if (isBaited) Color.rgb(103, 232, 249) else Color.rgb(253, 230, 138)
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 27f
        p.textAlign = Paint.Align.LEFT
        c.drawText(if (isBaited) "BAITED!" else "BLOCKING!", 68f, 50f, p)

        return uploadTexture(bmp, repeat = false, mipmaps = true)
    }

    /** Checkered black-and-white + gold Start/Finish overhead archway banner texture (768x160). */
    fun createFinishBannerTexture(): Int {
        val w = 768
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep motorsport carbon background
        c.drawColor(Color.rgb(16, 20, 28))

        // Left & right checkered flag bands (4 rows x 5 cols)
        val cell = 24f
        val rows = 6
        val cols = 5
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val isWhite = (r + col) % 2 == 0
                p.color = if (isWhite) Color.rgb(245, 248, 252) else Color.rgb(22, 26, 34)
                val yTop = 8f + r * cell
                c.drawRect(12f + col * cell, yTop, 12f + (col + 1) * cell, yTop + cell, p)
                val rx = w - 12f - (cols - col) * cell
                c.drawRect(rx, yTop, rx + cell, yTop + cell, p)
            }
        }

        // Gold racing top & bottom accent borders
        p.color = Color.rgb(245, 194, 48)
        c.drawRect(0f, 0f, w.toFloat(), 8f, p)
        c.drawRect(0f, h - 8f, w.toFloat(), h.toFloat(), p)

        // Crisp center title
        p.color = Color.WHITE
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 50f
        c.drawText("START / FINISH", w * 0.5f, 82f, p)

        p.color = Color.rgb(56, 189, 248)
        p.textSize = 24f
        c.drawText("APEX LOOP CIRCUIT  •  2400M", w * 0.5f, 122f, p)

        return uploadTexture(bmp, repeat = false, mipmaps = true)
    }

    private fun uploadTexture(bmp: Bitmap, repeat: Boolean, mipmaps: Boolean): Int {
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            if (mipmaps) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        if (mipmaps) {
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        }
        bmp.recycle()
        return tex[0]
    }
}
