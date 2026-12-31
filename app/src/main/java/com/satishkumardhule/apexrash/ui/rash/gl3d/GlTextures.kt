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
import androidx.core.graphics.createBitmap
import kotlin.random.Random

/**
 * Procedural mipmapped OpenGL texture generators (zero external PNG assets).
 */
object GlTextures {

    enum class RoadSurfaceStyle {
        ASPHALT,
        DESERT_SAND,
        SNOW_ICE,
        DIRT_GRAVEL,
        WET_NEON,
        SALT_FLAT
    }

    /** Convenience wrapper for standard motorsport asphalt highway texture. */
    fun createAsphaltTexture(): Int = createRoadTexture(RoadSurfaceStyle.ASPHALT)

    /**
     * 1024x1024 repeating 4-lane highway texture tailored per terrain style.
     * Alpha channel encodes packed PBR roughness (high = matte dust/earth, low = glossy wet/icy tire tracks).
     */
    fun createRoadTexture(style: RoadSurfaceStyle): Int {
        val size = 1024
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        data class Palette(
            val base: Int,
            val shoulder: Int,
            val curbA: Int,
            val curbB: Int,
            val rutMid: Int,
            val rutAlpha: Int,
            val rutRgb: Triple<Int, Int, Int>,
            val grainBright: Triple<Int, Int, Int>,
            val grainDark: Triple<Int, Int, Int>,
            val grainCount: Int,
            val leftLine: Int,
            val rightLine: Int,
            val dashLine: Int,
            val seamColor: Int,
            val seed: Int
        )

        val pal = when (style) {
            RoadSurfaceStyle.ASPHALT -> Palette(
                base = Color.argb(236, 78, 86, 96),
                shoulder = Color.argb(248, 198, 192, 180),
                curbA = Color.argb(220, 178, 56, 50),
                curbB = Color.argb(240, 228, 222, 210),
                rutMid = Color.argb(95, 44, 50, 60),
                rutAlpha = 176,
                rutRgb = Triple(56, 62, 72),
                grainBright = Triple(178, 188, 198),
                grainDark = Triple(34, 40, 48),
                grainCount = 5200,
                leftLine = Color.argb(254, 244, 188, 70),
                rightLine = Color.argb(254, 246, 244, 238),
                dashLine = Color.argb(250, 244, 242, 236),
                seamColor = Color.argb(28, 20, 26, 34),
                seed = 42
            )
            RoadSurfaceStyle.DESERT_SAND -> Palette(
                base = Color.argb(248, 118, 96, 76),
                shoulder = Color.argb(252, 216, 166, 108),
                curbA = Color.argb(230, 192, 92, 46),
                curbB = Color.argb(242, 238, 214, 172),
                rutMid = Color.argb(88, 74, 54, 38),
                rutAlpha = 224,
                rutRgb = Triple(84, 66, 50),
                grainBright = Triple(236, 196, 140),
                grainDark = Triple(68, 46, 30),
                grainCount = 7200,
                leftLine = Color.argb(238, 248, 198, 96),
                rightLine = Color.argb(228, 244, 228, 196),
                dashLine = Color.argb(220, 248, 214, 142),
                seamColor = Color.argb(38, 94, 62, 34),
                seed = 137
            )
            RoadSurfaceStyle.SNOW_ICE -> Palette(
                base = Color.argb(196, 112, 130, 148),
                shoulder = Color.argb(246, 228, 238, 248),
                curbA = Color.argb(232, 62, 158, 214),
                curbB = Color.argb(248, 242, 248, 255),
                rutMid = Color.argb(86, 62, 86, 112),
                rutAlpha = 112,
                rutRgb = Triple(92, 122, 150),
                grainBright = Triple(240, 248, 255),
                grainDark = Triple(64, 82, 102),
                grainCount = 5800,
                leftLine = Color.argb(250, 250, 168, 62),
                rightLine = Color.argb(252, 242, 248, 255),
                dashLine = Color.argb(242, 226, 240, 255),
                seamColor = Color.argb(46, 196, 220, 242),
                seed = 211
            )
            RoadSurfaceStyle.DIRT_GRAVEL -> Palette(
                base = Color.argb(252, 126, 86, 62),
                shoulder = Color.argb(254, 168, 112, 72),
                curbA = Color.argb(218, 156, 72, 42),
                curbB = Color.argb(226, 214, 184, 148),
                rutMid = Color.argb(104, 72, 44, 28),
                rutAlpha = 240,
                rutRgb = Triple(86, 56, 38),
                grainBright = Triple(212, 168, 124),
                grainDark = Triple(56, 34, 20),
                grainCount = 8600,
                leftLine = Color.argb(200, 232, 206, 162),
                rightLine = Color.argb(190, 226, 210, 184),
                dashLine = Color.argb(176, 236, 218, 188),
                seamColor = Color.argb(42, 58, 34, 20),
                seed = 309
            )
            RoadSurfaceStyle.WET_NEON -> Palette(
                base = Color.argb(164, 52, 60, 74),
                shoulder = Color.argb(214, 112, 124, 142),
                curbA = Color.argb(244, 214, 64, 96),
                curbB = Color.argb(244, 186, 216, 238),
                rutMid = Color.argb(108, 22, 28, 38),
                rutAlpha = 92,
                rutRgb = Triple(34, 44, 60),
                grainBright = Triple(162, 186, 212),
                grainDark = Triple(18, 24, 34),
                grainCount = 4600,
                leftLine = Color.argb(254, 92, 234, 250),
                rightLine = Color.argb(254, 246, 248, 255),
                dashLine = Color.argb(252, 232, 244, 255),
                seamColor = Color.argb(44, 16, 22, 32),
                seed = 419
            )
            RoadSurfaceStyle.SALT_FLAT -> Palette(
                base = Color.argb(212, 198, 208, 216),
                shoulder = Color.argb(244, 232, 240, 246),
                curbA = Color.argb(232, 56, 178, 212),
                curbB = Color.argb(248, 244, 248, 252),
                rutMid = Color.argb(72, 134, 152, 166),
                rutAlpha = 148,
                rutRgb = Triple(152, 168, 180),
                grainBright = Triple(252, 254, 255),
                grainDark = Triple(132, 148, 162),
                grainCount = 6000,
                leftLine = Color.argb(252, 244, 174, 52),
                rightLine = Color.argb(252, 56, 178, 212),
                dashLine = Color.argb(238, 92, 118, 140),
                seamColor = Color.argb(36, 134, 152, 168),
                seed = 509
            )
        }

        // Fill base road surface
        c.drawColor(pal.base)

        // Outer shoulder strips
        val shoulderW = size * 0.062f
        p.color = pal.shoulder
        c.drawRect(0f, 0f, shoulderW, size.toFloat(), p)
        c.drawRect(size - shoulderW, 0f, size.toFloat(), size.toFloat(), p)

        // Alternating motorsport curb / berm rumble notches along shoulder edge
        var ry = 0f
        var stripeIdx = 0
        while (ry < size) {
            p.color = if (stripeIdx % 2 == 0) pal.curbA else pal.curbB
            c.drawRect(shoulderW - 16f, ry, shoulderW - 2f, ry + 32f, p)
            c.drawRect(size - shoulderW + 2f, ry, size - shoulderW + 16f, ry + 32f, p)
            ry += 32f
            stripeIdx++
        }

        val roadLeft = shoulderW
        val roadRight = size - shoulderW
        val roadW = roadRight - roadLeft
        val laneW = roadW / 4f
        val rng = Random(pal.seed)

        // Terrain-specific shoulder drift intrusions (sand gusts / snow drifts / red dirt bleed)
        if (style == RoadSurfaceStyle.DESERT_SAND || style == RoadSurfaceStyle.SNOW_ICE || style == RoadSurfaceStyle.DIRT_GRAVEL) {
            val driftColor = when (style) {
                RoadSurfaceStyle.DESERT_SAND -> Color.argb(120, 218, 172, 112)
                RoadSurfaceStyle.SNOW_ICE -> Color.argb(148, 232, 242, 252)
                else -> Color.argb(115, 168, 114, 74)
            }
            for (i in 0 until 26) {
                val dy = rng.nextFloat() * size
                val dh = 40f + rng.nextFloat() * 120f
                val reach = 28f + rng.nextFloat() * 96f
                p.shader = LinearGradient(
                    roadLeft, dy, roadLeft + reach, dy,
                    intArrayOf(driftColor, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawOval(RectF(roadLeft - 14f, dy, roadLeft + reach, dy + dh), p)
                p.shader = LinearGradient(
                    roadRight, dy, roadRight - reach, dy,
                    intArrayOf(driftColor, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawOval(RectF(roadRight - reach, dy + 16f, roadRight + 14f, dy + 16f + dh), p)
            }
            p.shader = null
        }

        // Subtle twin tire-wear ruts per lane (packed roughness alpha written down center!)
        for (laneIdx in 0..3) {
            val laneCenter = roadLeft + laneW * (laneIdx + 0.5f)
            val rutOffset = laneW * 0.22f
            for (side in -1..1 step 2) {
                val rx = laneCenter + side * rutOffset
                val rw = laneW * 0.26f
                p.shader = LinearGradient(
                    rx - rw * 0.5f, 0f, rx + rw * 0.5f, 0f,
                    intArrayOf(Color.TRANSPARENT, pal.rutMid, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(rx - rw * 0.5f, 0f, rx + rw * 0.5f, size.toFloat(), p)
                p.shader = null
                p.color = Color.argb(pal.rutAlpha, pal.rutRgb.first, pal.rutRgb.second, pal.rutRgb.third)
                p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC)
                c.drawRect(rx - rw * 0.24f, 0f, rx + rw * 0.24f, size.toFloat(), p)
                p.xfermode = null
            }
        }

        // Wet mirror-like puddle streaks on wet neon roads or subtle ice glazes on snow roads
        if (style == RoadSurfaceStyle.WET_NEON || style == RoadSurfaceStyle.SNOW_ICE) {
            val glazeAlpha = if (style == RoadSurfaceStyle.WET_NEON) 68 else 110
            val glazeRgb = if (style == RoadSurfaceStyle.WET_NEON) Triple(38, 52, 72) else Triple(200, 224, 246)
            for (i in 0 until 18) {
                val px = roadLeft + rng.nextFloat() * roadW
                val py = rng.nextFloat() * size
                val pw = 24f + rng.nextFloat() * 76f
                val ph = 84f + rng.nextFloat() * 210f
                p.color = Color.argb(glazeAlpha, glazeRgb.first, glazeRgb.second, glazeRgb.third)
                c.drawOval(RectF(px - pw * 0.5f, py, px + pw * 0.5f, py + ph), p)
            }
        }

        // Subtle beveled curb shadow & expansion joints / terrain ripples
        p.color = Color.argb(66, 20, 24, 32)
        c.drawRect(shoulderW, 0f, shoulderW + 8f, size.toFloat(), p)
        c.drawRect(size - shoulderW - 8f, 0f, size - shoulderW, size.toFloat(), p)
        p.color = pal.seamColor
        val joints = if (style == RoadSurfaceStyle.DIRT_GRAVEL) 10 else 4
        for (jy in 0 until joints) {
            val y = jy * (size / joints.toFloat())
            c.drawRect(roadLeft, y, roadRight, y + (if (style == RoadSurfaceStyle.DIRT_GRAVEL) 5f else 3f), p)
        }

        // Multi-scale mineral aggregate / sand / gravel / salt grain noise
        for (i in 0 until pal.grainCount) {
            val gx = roadLeft + rng.nextFloat() * roadW
            val gy = rng.nextFloat() * size
            val bright = rng.nextFloat() > 0.48f
            val alpha = 12 + rng.nextInt(if (style == RoadSurfaceStyle.DIRT_GRAVEL) 44 else 24)
            val rgb = if (bright) pal.grainBright else pal.grainDark
            p.color = Color.argb(alpha, rgb.first, rgb.second, rgb.third)
            val dot = if (style == RoadSurfaceStyle.DIRT_GRAVEL) (1.2f + rng.nextFloat() * 3.8f) else (1.0f + rng.nextFloat() * 2.2f)
            c.drawRect(gx, gy, gx + dot, gy + dot, p)
        }

        // High-speed parallax streaks (tar / sand / gravel ruts)
        for (i in 0 until 210) {
            val sx = roadLeft + rng.nextFloat() * roadW
            val sy = rng.nextFloat() * size
            val sh = 20f + rng.nextFloat() * 64f
            val rgb = pal.grainDark
            p.color = Color.argb(18 + rng.nextInt(18), rgb.first, rgb.second, rgb.third)
            c.drawRect(sx, sy, sx + 2.0f, sy + sh, p)
        }

        // Edge lines
        p.color = pal.leftLine
        c.drawRect(roadLeft + 12f, 0f, roadLeft + 28f, size.toFloat(), p)
        p.color = pal.rightLine
        c.drawRect(roadRight - 28f, 0f, roadRight - 12f, size.toFloat(), p)

        // Dashed interior lane dividers
        p.color = pal.dashLine
        for (laneIdx in 1..3) {
            val dx = roadLeft + laneW * laneIdx
            val phaseShift = if (laneIdx == 2) 52 else 0
            var y = 18 + phaseShift
            while (y < size) {
                val yEnd = (y + 92).coerceAtMost(size)
                c.drawRect(dx - 6.5f, y.toFloat(), dx + 6.5f, yEnd.toFloat(), p)
                y += 172
            }
        }

        return uploadTexture(bmp, repeat = true, mipmaps = true)
    }

    /** Soft elliptical ambient occlusion contact shadow blob under every sedan. */
    fun createContactShadowTexture(): Int {
        val size = 128
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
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
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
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
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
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

    /** Multi-lobed soft cumulus puff sprite for billowing smoke, radiator steam & fire wisps. */
    fun createSmokePuffTexture(): Int {
        val size = 128
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Overlapping soft cloud lobes produce organic volumetric edges instead of flat spheres
        val lobes = arrayOf(
            floatArrayOf(0.50f, 0.50f, 0.42f, 210f),
            floatArrayOf(0.36f, 0.46f, 0.30f, 165f),
            floatArrayOf(0.64f, 0.48f, 0.29f, 160f),
            floatArrayOf(0.48f, 0.34f, 0.28f, 150f),
            floatArrayOf(0.54f, 0.64f, 0.26f, 135f),
            floatArrayOf(0.39f, 0.60f, 0.22f, 120f),
            floatArrayOf(0.62f, 0.36f, 0.22f, 120f)
        )
        for (l in lobes) {
            val cx = l[0] * size
            val cy = l[1] * size
            val r = l[2] * size
            val a = l[3].toInt()
            p.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(Color.argb(a, 255, 255, 255), Color.argb((a * 0.52f).toInt(), 242, 245, 250), Color.TRANSPARENT),
                floatArrayOf(0.0f, 0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r, p)
        }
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
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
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
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Rich golden-hour Pacific coastal sky dome: deep cerulean zenith -> crisp azure -> apricot-gold horizon -> coastal bounce
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.rgb(28, 72, 138),    // Deep cinematic cobalt zenith
                Color.rgb(66, 134, 206),   // Crisp azure mid-sky
                Color.rgb(164, 198, 226),  // Luminous lower sky
                Color.rgb(252, 212, 162),  // Warm apricot-gold horizon band
                Color.rgb(232, 168, 114),  // Low amber coastal glow
                Color.rgb(92, 108, 96),    // Sunlit olive coastal bounce
                Color.rgb(54, 62, 74)      // Deep slate asphalt bounce for rich clearcoat contrast
            ),
            floatArrayOf(0.0f, 0.22f, 0.39f, 0.485f, 0.525f, 0.62f, 1.0f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // Low golden-hour solar scatter bloom aligned diagonally left-front
        val sunX = w * 0.16f
        val sunY = h * 0.33f
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, w * 0.28f,
                intArrayOf(
                    Color.argb(255, 255, 246, 218),
                    Color.argb(165, 255, 206, 138),
                    Color.argb(58, 244, 164, 102),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.18f, 0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(sx - w * 0.30f, sunY - h * 0.26f, sx + w * 0.30f, sunY + h * 0.24f), p)
        }
        p.shader = null

        // Sculpted golden-lit cumulus cloud decks with cool indigo undersides for dramatic car roof reflections
        val rng = Random(107)
        for (layer in 0..1) {
            val count = if (layer == 0) 14 else 20
            for (i in 0 until count) {
                val cx = (i.toFloat() / count) * w + (rng.nextFloat() - 0.5f) * 58f
                val cy = if (layer == 0) (112f + rng.nextFloat() * 68f) else (168f + rng.nextFloat() * 52f)
                val rx = (52f + rng.nextFloat() * 88f) * (if (layer == 0) 1.25f else 0.92f)
                val ry = (13f + rng.nextFloat() * 20f) * (if (layer == 0) 1.15f else 0.80f)
                for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
                    val wx = cx + wrapShift
                    if (wx + rx < 0f || wx - rx > w) continue
                    // Cool violet-slate underside
                    p.color = Color.argb(if (layer == 0) 88 else 110, 128, 138, 166)
                    c.drawOval(RectF(wx - rx * 0.88f, cy + ry * 0.12f, wx + rx * 0.88f, cy + ry * 0.95f), p)
                    // Warm sunlit cream-gold crown
                    p.color = Color.argb(if (layer == 0) 132 else 156, 255, 244, 224)
                    c.drawOval(RectF(wx - rx, cy - ry, wx + rx, cy + ry * 0.65f), p)
                }
            }
        }

        // Crisp high-energy solar disc
        for (wrapShift in floatArrayOf(-w.toFloat(), 0f, w.toFloat())) {
            val sx = sunX + wrapShift
            p.shader = RadialGradient(
                sx, sunY, 62f,
                intArrayOf(
                    Color.rgb(255, 254, 244),
                    Color.argb(230, 255, 226, 164),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.0f, 0.24f, 1.0f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sunY, 62f, p)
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
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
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
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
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
