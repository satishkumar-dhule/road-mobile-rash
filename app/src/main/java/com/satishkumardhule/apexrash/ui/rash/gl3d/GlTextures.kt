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

        // Rich charcoal-slate dusk asphalt for crisp sunset specular contrast
        // Alpha encodes surface ROUGHNESS (255 = matte, 70 = glossy tire-polished rut / damp glint)
        c.drawColor(Color.argb(226, 44, 46, 54))

        // Concrete outer shoulders (left & right 6.8% margins, matte concrete)
        val shoulderW = size * 0.068f
        p.color = Color.argb(242, 148, 142, 134)
        c.drawRect(0f, 0f, shoulderW, size.toFloat(), p)
        c.drawRect(size - shoulderW, 0f, size.toFloat(), size.toFloat(), p)
        // Subtle expansion joints on concrete shoulders
        p.color = Color.argb(120, 74, 70, 66)
        p.strokeWidth = 3f
        for (y in 0 until size step 128) {
            c.drawLine(0f, y.toFloat(), shoulderW, y.toFloat(), p)
            c.drawLine(size - shoulderW, y.toFloat(), size.toFloat(), y.toFloat(), p)
        }

        // Asphalt playable span
        val roadLeft = shoulderW
        val roadRight = size - shoulderW
        val roadW = roadRight - roadLeft

        // Polished twin tire-wear tracks down each lane (darker + noticeably lower roughness in alpha via DST_OUT blend!)
        val laneW = roadW / 4f
        val dstOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        }
        for (lane in 0..3) {
            val laneCx = roadLeft + laneW * (lane + 0.5f)
            for (side in -1..1 step 2) {
                val trackX = laneCx + side * laneW * 0.19f
                val grad = LinearGradient(
                    trackX - laneW * 0.16f, 0f,
                    trackX + laneW * 0.16f, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(92, 18, 20, 26), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                p.shader = grad
                c.drawRect(trackX - laneW * 0.16f, 0f, trackX + laneW * 0.16f, size.toFloat(), p)

                // Lower roughness channel down the twin tire tracks so golden sunset gleams right along each lane!
                dstOutPaint.shader = LinearGradient(
                    trackX - laneW * 0.15f, 0f,
                    trackX + laneW * 0.15f, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(138, 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(trackX - laneW * 0.15f, 0f, trackX + laneW * 0.15f, size.toFloat(), dstOutPaint)
            }
        }
        p.shader = null
        dstOutPaint.shader = null

        // Subtle longitudinal tarred crack seams & damp specular patch glints
        val rng = Random(42)
        for (i in 0 until 14) {
            val px = roadLeft + rng.nextFloat() * roadW
            val py = rng.nextFloat() * size
            val rx = 18f + rng.nextFloat() * 44f
            val ry = 42f + rng.nextFloat() * 96f
            dstOutPaint.shader = RadialGradient(
                px, py, ry,
                intArrayOf(Color.argb(115, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0.0f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(px - rx, py - ry, px + rx, py + ry), dstOutPaint)
        }
        dstOutPaint.shader = null

        // Fine procedural mineral aggregate grain across road + shoulders (subtle sparkle without hurting alpha gloss)
        p.xfermode = null
        for (i in 0 until 26000) {
            val gx = rng.nextInt(size).toFloat()
            val gy = rng.nextInt(size).toFloat()
            val bright = rng.nextBoolean()
            val alpha = 16 + rng.nextInt(30)
            p.color = if (bright) Color.argb(alpha, 206, 198, 190) else Color.argb(alpha, 18, 20, 26)
            val dot = 1f + rng.nextFloat() * 1.9f
            c.drawRect(gx, gy, gx + dot, gy + dot, p)
        }

        // Crisp subtle longitudinal asphalt paving seams + sealed tar lines
        p.strokeWidth = 2.4f
        p.color = Color.argb(56, 14, 15, 19)
        for (i in 1..3) {
            val seamX = roadLeft + laneW * i
            c.drawLine(seamX, 0f, seamX, size.toFloat(), p)
        }
        p.strokeWidth = 1.6f
        p.color = Color.argb(42, 12, 13, 18)
        for (i in 0 until 6) {
            val tx = roadLeft + rng.nextFloat() * (roadW - 60f)
            val ty = rng.nextFloat() * size
            c.drawLine(tx, ty, tx + (rng.nextFloat() - 0.5f) * 32f, ty + 80f + rng.nextFloat() * 120f, p)
        }

        // Solid amber-gold line on far-left shoulder & crisp warm-white line on far-right shoulder (high roughness matte paint)
        p.color = Color.argb(248, 250, 194, 52)
        c.drawRect(roadLeft + 8f, 0f, roadLeft + 24f, size.toFloat(), p)
        p.color = Color.argb(246, 245, 241, 232)
        c.drawRect(roadRight - 24f, 0f, roadRight - 8f, size.toFloat(), p)

        // Subtle shoulder rumble strip ticks
        p.color = Color.argb(96, 48, 46, 44)
        for (y in 0 until size step 32) {
            c.drawRect(roadLeft - 14f, y.toFloat(), roadLeft - 3f, y + 12f, p)
            c.drawRect(roadRight + 3f, y.toFloat(), roadRight + 14f, y + 12f, p)
        }

        // Crisp dashed warm-white lane dividers across ALL 3 interior lane boundaries
        p.color = Color.argb(244, 246, 242, 234)
        for (laneIdx in 1..3) {
            val dx = roadLeft + laneW * laneIdx
            for (y in 20 until size step 170) {
                c.drawRoundRect(RectF(dx - 6f, y.toFloat(), dx + 6f, y + 84f), 3f, 3f, p)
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

        // Vertical twilight-indigo -> dusty rose -> glowing apricot -> warm solar horizon -> dusky ground
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.rgb(24, 39, 78),     // Twilight indigo zenith
                Color.rgb(66, 56, 108),    // Deep slate violet
                Color.rgb(168, 92, 106),   // Dusty rose-coral
                Color.rgb(242, 152, 92),   // Warm sunset apricot
                Color.rgb(255, 224, 156),  // Luminous golden horizon
                Color.rgb(92, 68, 66),     // Distant dusk ridge bounce
                Color.rgb(42, 42, 48)      // Dark slate tarmac bounce
            ),
            floatArrayOf(0.0f, 0.22f, 0.36f, 0.45f, 0.50f, 0.58f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Broad atmospheric horizon sunset glow aligned to sunDir (-0.66, 0.30, -0.69): u ≈ 0.129, v ≈ 0.403
        val sunX = w * 0.13f
        val sunY = h * 0.41f
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, w * 0.32f,
                intArrayOf(
                    Color.argb(235, 255, 240, 198),
                    Color.argb(150, 255, 168, 86),
                    Color.argb(55, 224, 96, 98),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.20f, 0.55f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(sx - w * 0.34f, sunY - h * 0.26f, sx + w * 0.34f, sunY + h * 0.22f), p)
        }
        p.shader = null

        // Layered painterly sunset cumulus clouds: dusky lavender crowns + fiery golden-peach underbellies
        val rng = Random(107)
        for (layer in 0..1) {
            val count = if (layer == 0) 20 else 28
            for (i in 0 until count) {
                val cx = (i.toFloat() / count) * w + (rng.nextFloat() - 0.5f) * 48f
                val cy = if (layer == 0) (110f + rng.nextFloat() * 78f) else (168f + rng.nextFloat() * 64f)
                val rx = (52f + rng.nextFloat() * 88f) * (if (layer == 0) 1.25f else 0.92f)
                val ry = (11f + rng.nextFloat() * 19f) * (if (layer == 0) 1.15f else 0.78f)
                val rawDist = kotlin.math.abs(cx - sunX)
                val wrappedDist = kotlin.math.min(rawDist, w - rawDist)
                val warm = (1f - wrappedDist / (w * 0.5f)).coerceIn(0f, 1f)

                for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
                    val wx = cx + wrapShift
                    if (wx + rx < 0f || wx - rx > w) continue
                    // Soft dusky plum/lavender cloud body
                    p.color = Color.argb(
                        if (layer == 0) 96 else 120,
                        (118 + warm * 82).toInt(),
                        (82 + warm * 46).toInt(),
                        (118 - warm * 18).toInt()
                    )
                    c.drawOval(RectF(wx - rx, cy - ry, wx + rx, cy + ry), p)

                    // Warm sunlit apricot-gold lower rim
                    p.color = Color.argb(
                        if (layer == 0) 110 else 148,
                        255,
                        (164 + warm * 54).toInt(),
                        (98 + warm * 56).toInt()
                    )
                    c.drawOval(RectF(wx - rx * 0.88f, cy + ry * 0.08f, wx + rx * 0.88f, cy + ry * 0.88f), p)
                }
            }
        }

        // Intense warm golden sunset solar core + crisp specular halo (glides vividly across glossy roofs!)
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, 72f,
                intArrayOf(
                    Color.rgb(255, 252, 236),
                    Color.argb(230, 255, 214, 130),
                    Color.argb(80, 255, 132, 68),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.16f, 0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sunY, 72f, p)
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
