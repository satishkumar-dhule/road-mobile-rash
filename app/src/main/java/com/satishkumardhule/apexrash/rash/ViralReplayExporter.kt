package com.satishkumardhule.apexrash.rash

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * Lightweight, zero-FFmpeg 9:16 (720×1280 @ 30 fps) MP4 viral replay exporter
 * powered by Android's built-in MediaCodec (H.264/AVC) + MediaMuxer on a background dispatcher.
 *
 * Designed for YouTube Shorts, Instagram Reels, and WhatsApp Status sharing via FileProvider.
 */
object ViralReplayExporter {

    const val VIDEO_WIDTH = 720
    const val VIDEO_HEIGHT = 1280
    const val VIDEO_FPS = 30
    const val VIDEO_BITRATE = 3_200_000
    const val I_FRAME_INTERVAL_SEC = 1
    private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val MAX_CACHED_CLIPS = 5
    private const val MAX_EXPORT_FRAMES = 240 // 8.0s max crisp Shorts clip

    sealed interface ExportResult {
        data class Success(val mp4File: File, val durationSec: Float, val frameCount: Int) : ExportResult
        data class Unavailable(val reason: String) : ExportResult
        data class Failed(val reason: String) : ExportResult
    }

    /**
     * Checks whether the current device exposes a surface-input H.264/AVC encoder.
     */
    fun hasAvcEncoder(): Boolean {
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(MIME_AVC, ignoreCase = true) }
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun exportVerticalMp4(
        context: Context,
        clipData: ReplayClipExportData,
        encoderCheck: () -> Boolean = { hasAvcEncoder() },
        onProgress: (Float) -> Unit = {}
    ): ExportResult = withContext(Dispatchers.Default) {
        if (clipData.frames.isEmpty()) {
            return@withContext ExportResult.Failed("No replay frames captured yet. Finish a quick run first!")
        }
        if (!encoderCheck()) {
            return@withContext ExportResult.Unavailable(
                "H.264 video encoding is unavailable on this device."
            )
        }

        val outDir = File(context.cacheDir, "replays").apply { mkdirs() }
        pruneOldClips(outDir)
        val outFile = File(outDir, "roadslam_clip_${System.currentTimeMillis()}.mp4")

        val sampleFrames = downsampleFrames(clipData.frames, MAX_EXPORT_FRAMES)
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var muxerStarted = false

        try {
            val format = MediaFormat.createVideoFormat(MIME_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL_SEC)
            }
            encoder = MediaCodec.createEncoderByType(MIME_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            val painter = ClipFramePainter(clipData)
            var trackIndex = -1

            fun drain(endOfStream: Boolean) {
                val enc = encoder
                val mx = muxer
                if (endOfStream) enc.signalEndOfInputStream()
                var attempts = 0
                while (attempts < 400) {
                    val outIdx = enc.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            attempts++
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = mx.addTrack(enc.outputFormat)
                                mx.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encodedData = enc.getOutputBuffer(outIdx)
                            if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    mx.writeSampleData(trackIndex, encodedData, bufferInfo)
                                }
                            }
                            val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(outIdx, false)
                            if (eos) break
                        }
                    }
                }
            }

            val total = sampleFrames.size
            for (i in 0 until total) {
                val state = sampleFrames[i]
                val canvas = inputSurface.lockCanvas(null)
                try {
                    painter.drawFrame(canvas, state, i.toFloat() / (total - 1).coerceAtLeast(1))
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drain(endOfStream = false)
                if (i % 6 == 0 || i == total - 1) {
                    onProgress((i + 1).toFloat() / total)
                }
            }
            drain(endOfStream = true)

            if (!outFile.isFile || outFile.length() == 0L) {
                outFile.delete()
                return@withContext ExportResult.Failed("Clip export produced an empty file.")
            }
            val dur = total.toFloat() / VIDEO_FPS
            ExportResult.Success(mp4File = outFile, durationSec = dur, frameCount = total)
        } catch (t: Throwable) {
            outFile.delete()
            ExportResult.Failed(t.message ?: "Unable to encode video clip.")
        } finally {
            try {
                encoder?.stop()
            } catch (_: Throwable) {
            }
            try {
                encoder?.release()
            } catch (_: Throwable) {
            }
            try {
                inputSurface?.release()
            } catch (_: Throwable) {
            }
            try {
                if (muxerStarted) muxer?.stop()
            } catch (_: Throwable) {
            }
            try {
                muxer?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun downsampleFrames(frames: List<RashUiState>, maxFrames: Int): List<RashUiState> {
        if (frames.size <= maxFrames) return frames
        val step = (frames.size - 1).toFloat() / (maxFrames - 1).coerceAtLeast(1)
        return List(maxFrames) { idx -> frames[(idx * step).toInt().coerceIn(0, frames.lastIndex)] }
    }

    private fun pruneOldClips(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size <= MAX_CACHED_CLIPS) return
        for (i in MAX_CACHED_CLIPS until files.size) {
            files[i].delete()
        }
    }

    /**
     * Zero-allocation-friendly Android Canvas painter that renders a punchy vertical 9:16
     * highway frame + triggering PettyReactionPip rage bubble + payout badge + watermark.
     */
    private class ClipFramePainter(private val clip: ReplayClipExportData) {
        private val w = VIDEO_WIDTH.toFloat()
        private val h = VIDEO_HEIGHT.toFloat()
        private val horizonY = h * 0.38f

        private val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, horizonY,
                intArrayOf(Color.rgb(9, 14, 28), Color.rgb(34, 48, 82), Color.rgb(228, 128, 62)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val groundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 42, 36) }
        private val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 34, 44) }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 244, 247, 250)
            strokeWidth = 6f
        }
        private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 198, 72)
            strokeWidth = 8f
        }
        private val carPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val roadPath = Path()
        private val rect = RectF()

        fun drawFrame(c: Canvas, s: RashUiState, progress: Float) {
            // Sky & terrain base
            c.drawRect(0f, 0f, w, horizonY + 4f, skyPaint)
            c.drawRect(0f, horizonY, w, h, groundPaint)

            // 4-lane perspective highway trapezoid
            val topHalfW = w * 0.08f
            val botHalfW = w * 0.46f
            val cx = w * 0.5f - s.playerX * 48f
            roadPath.reset()
            roadPath.moveTo(cx - topHalfW, horizonY)
            roadPath.lineTo(cx + topHalfW, horizonY)
            roadPath.lineTo(w * 0.5f + botHalfW, h)
            roadPath.lineTo(w * 0.5f - botHalfW, h)
            roadPath.close()
            c.drawPath(roadPath, roadPaint)

            // Scrolling lane markings
            val scroll = (s.playerZ * 0.14f) % 1f
            for (seg in 0..10) {
                val t0 = ((seg + scroll) / 11f).coerceIn(0f, 1f)
                val t1 = (t0 + 0.048f).coerceAtMost(1f)
                val p0 = t0 * t0
                val p1 = t1 * t1
                val y0 = horizonY + (h - horizonY) * p0
                val y1 = horizonY + (h - horizonY) * p1
                for (lane in listOf(-0.5f, 0f, 0.5f)) {
                    val x0 = cx + lane * (topHalfW * 2f) * (1f - p0) + lane * (botHalfW * 2f) * p0
                    val x1 = cx + lane * (topHalfW * 2f) * (1f - p1) + lane * (botHalfW * 2f) * p1
                    linePaint.strokeWidth = 2.5f + p1 * 6.5f
                    c.drawLine(x0, y0, x1, y1, linePaint)
                }
            }
            // Gold highway shoulder lines
            edgePaint.strokeWidth = 6f
            c.drawLine(cx - topHalfW, horizonY, w * 0.5f - botHalfW, h, edgePaint)
            c.drawLine(cx + topHalfW, horizonY, w * 0.5f + botHalfW, h, edgePaint)

            // Traffic sedans sorted far -> near
            for (car in s.traffic) {
                val dz = car.z - s.playerZ
                if (dz < -6f || dz > 140f) continue
                val depth = (1f - (dz / 145f)).coerceIn(0.05f, 1f)
                val p = depth * depth
                val y = horizonY + (h * 0.80f - horizonY) * p
                val span = topHalfW + (botHalfW - topHalfW) * p
                val x = cx + car.x * span * 0.88f
                val carW = (30f + p * 116f)
                val carH = carW * 0.58f
                val rgb = Color.rgb((car.color.red * 255).toInt(), (car.color.green * 255).toInt(), (car.color.blue * 255).toInt())
                drawSedan(c, x, y, carW, carH, rgb, isPolice = false, wrecked = car.aiState == PettyAiState.WRECKED)
            }

            // Police interceptors with flashing red/blue lightbars
            for (cop in s.policeUnits) {
                if (cop.state == PolicePursuitState.EVADED) continue
                val dz = cop.z - s.playerZ
                if (dz < -8f || dz > 140f) continue
                val depth = (1f - (dz / 145f)).coerceIn(0.06f, 1f)
                val p = depth * depth
                val y = horizonY + (h * 0.80f - horizonY) * p
                val span = topHalfW + (botHalfW - topHalfW) * p
                val x = cx + cop.x * span * 0.88f
                val carW = (34f + p * 124f)
                drawSedan(c, x, y, carW, carW * 0.58f, Color.rgb(30, 41, 59), isPolice = true, wrecked = cop.state == PolicePursuitState.WRECKED, flashPhase = progress * 40f)
            }

            // Player hero sedan
            val pBike = RashCatalog.bikeById(s.playerBikeId)
            val pRgb = Color.rgb((pBike.primaryColor.red * 255).toInt(), (pBike.primaryColor.green * 255).toInt(), (pBike.primaryColor.blue * 255).toInt())
            val px = w * 0.5f + s.playerX * (botHalfW * 0.72f)
            val py = h * 0.77f - s.playerY * 32f
            drawSedan(c, px, py, 168f, 96f, pRgb, isPolice = false, wrecked = s.wreckSlowMo, isPlayer = true)

            // Subtle cinema edge bars for crisp text contrast
            cardPaint.color = Color.argb(185, 6, 10, 18)
            c.drawRect(0f, 0f, w, 168f, cardPaint)
            c.drawRect(0f, h - 188f, w, h, cardPaint)

            // Top badge + speed/track telemetry
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.rgb(255, 206, 84)
            textPaint.textSize = 28f
            c.drawText("DIRECTOR'S CUT • ${clip.trackName.uppercase()}", w * 0.5f, 74f, textPaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = 44f
            c.drawText("${s.playerSpeed.toInt()} MPH", w * 0.5f, 128f, textPaint)

            // Burned-in viral highlight payout badge & PettyReactionPip rage quote bubble
            val hl = clip.highlight
            if (hl != null && progress > 0.14f) {
                val accentInt = hl.accentArgb.toInt()
                // Payout pill
                rect.set(w * 0.12f, 210f, w * 0.88f, 304f)
                cardPaint.color = Color.argb(228, 10, 16, 28)
                c.drawRoundRect(rect, 22f, 22f, cardPaint)
                strokePaint.color = accentInt
                strokePaint.strokeWidth = 4f
                c.drawRoundRect(rect, 22f, 22f, strokePaint)
                textPaint.textSize = 36f
                textPaint.color = accentInt
                c.drawText("${hl.badgeTitle}  ${hl.payoutText}", w * 0.5f, 270f, textPaint)

                // Rival quote bubble
                if (hl.rivalQuote.isNotBlank()) {
                    rect.set(w * 0.10f, 326f, w * 0.90f, 412f)
                    cardPaint.color = Color.argb(214, 20, 26, 40)
                    c.drawRoundRect(rect, 18f, 18f, cardPaint)
                    textPaint.textSize = 27f
                    textPaint.color = Color.rgb(236, 242, 248)
                    val safeQuote = if (hl.rivalQuote.length > 42) hl.rivalQuote.take(40) + "…" else hl.rivalQuote
                    c.drawText("\"$safeQuote\"", w * 0.5f, 378f, textPaint)
                }
            }

            // Bottom subtle watermark + Play Store tagline
            textPaint.color = Color.rgb(255, 206, 84)
            textPaint.textSize = 38f
            c.drawText("ROAD SLAM", w * 0.5f, h - 108f, textPaint)
            textPaint.color = Color.argb(220, 210, 222, 236)
            textPaint.textSize = 24f
            c.drawText("Outsmart the Traffic • Signal Trap 3D", w * 0.5f, h - 68f, textPaint)

            // Crisp progress bar along bottom edge
            cardPaint.color = Color.argb(80, 255, 255, 255)
            c.drawRect(0f, h - 12f, w, h, cardPaint)
            cardPaint.color = Color.rgb(255, 206, 84)
            c.drawRect(0f, h - 12f, w * progress.coerceIn(0f, 1f), h, cardPaint)
        }

        private fun drawSedan(
            c: Canvas,
            cx: Float,
            cy: Float,
            cw: Float,
            ch: Float,
            bodyColor: Int,
            isPolice: Boolean,
            wrecked: Boolean,
            isPlayer: Boolean = false,
            flashPhase: Float = 0f
        ) {
            c.save()
            if (wrecked) c.rotate(18f * sin(cx * 0.05f), cx, cy)
            // Ground shadow
            glowPaint.color = Color.argb(120, 0, 0, 0)
            rect.set(cx - cw * 0.54f, cy + ch * 0.25f, cx + cw * 0.54f, cy + ch * 0.56f)
            c.drawOval(rect, glowPaint)

            // Body shell
            carPaint.color = if (wrecked) Color.rgb(66, 62, 58) else bodyColor
            rect.set(cx - cw * 0.5f, cy - ch * 0.24f, cx + cw * 0.5f, cy + ch * 0.42f)
            c.drawRoundRect(rect, cw * 0.12f, cw * 0.12f, carPaint)

            // Cabin roof & glass
            carPaint.color = Color.rgb(22, 30, 44)
            rect.set(cx - cw * 0.34f, cy - ch * 0.56f, cx + cw * 0.34f, cy - ch * 0.08f)
            c.drawRoundRect(rect, cw * 0.1f, cw * 0.1f, carPaint)

            // Taillight bar
            glowPaint.color = if (isPlayer) Color.rgb(255, 58, 72) else Color.rgb(220, 48, 56)
            rect.set(cx - cw * 0.44f, cy - ch * 0.02f, cx - cw * 0.16f, cy + ch * 0.14f)
            c.drawRoundRect(rect, 4f, 4f, glowPaint)
            rect.set(cx + cw * 0.16f, cy - ch * 0.02f, cx + cw * 0.44f, cy + ch * 0.14f)
            c.drawRoundRect(rect, 4f, 4f, glowPaint)

            // Police red/blue strobe bar
            if (isPolice) {
                val redOn = abs(sin(flashPhase)) > 0.5f
                glowPaint.color = if (redOn) Color.rgb(255, 42, 68) else Color.rgb(42, 168, 255)
                rect.set(cx - cw * 0.24f, cy - ch * 0.66f, cx, cy - ch * 0.54f)
                c.drawRoundRect(rect, 4f, 4f, glowPaint)
                glowPaint.color = if (!redOn) Color.rgb(255, 42, 68) else Color.rgb(42, 168, 255)
                rect.set(cx, cy - ch * 0.66f, cx + cw * 0.24f, cy - ch * 0.54f)
                c.drawRoundRect(rect, 4f, 4f, glowPaint)
            }
            c.restore()
        }
    }
}
