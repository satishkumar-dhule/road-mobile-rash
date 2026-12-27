package com.satishkumardhule.apexrash.ui.rash.canvas2d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.satishkumardhule.apexrash.ui.rash.MetricDims
import kotlin.math.abs

/**
 * Zero-allocation ring buffer of persistent tire skid marks, wet/ice skate-style scratch
 * trails, and nitro wake streaks projected onto the curved 2.5D highway surface.
 */
internal class RashTrailBuffer(private val capacity: Int = 64) {
    private val xNorm = FloatArray(capacity)
    private val zWorld = FloatArray(capacity)
    private val life = FloatArray(capacity)
    private val kind = ByteArray(capacity) // 0 = rubber skid, 1 = ice/wet wake, 2 = nitro cyan
    private var head = 0
    private var lastSampleZ = -999f

    fun reset() {
        head = 0
        lastSampleZ = -999f
        for (i in 0 until capacity) life[i] = 0f
    }

    fun record(
        playerX: Float,
        playerZ: Float,
        playerY: Float,
        speed: Float,
        tireSlip: Float,
        nitro: Boolean,
        wetOrSnow: Boolean,
        dtHint: Float = 0.016f
    ) {
        if (playerZ < 2f || playerZ < lastSampleZ - 4f) {
            reset()
        }
        val decay = (dtHint * 0.56f).coerceIn(0.004f, 0.05f)
        for (i in 0 until capacity) {
            if (life[i] > 0f) {
                life[i] = (life[i] - decay).coerceAtLeast(0f)
            }
        }
        if (playerY > 0.08f || speed < 42f) return
        if (abs(playerZ - lastSampleZ) < 1.15f) return

        val shouldEmit = nitro || tireSlip > 0.24f || wetOrSnow
        if (!shouldEmit) return

        xNorm[head] = playerX
        zWorld[head] = playerZ
        life[head] = 1f
        kind[head] = when {
            nitro -> 2
            wetOrSnow -> 1
            else -> 0
        }
        head = (head + 1) % capacity
        lastSampleZ = playerZ
    }

    private val nearOut = FloatArray(3)

    fun drawProjected(
        scope: DrawScope,
        playerZ: Float,
        playerX: Float,
        focalPx: Float,
        camZ: Float,
        sampleRoad: (Float, FloatArray) -> Boolean
    ) {
        if (!sampleRoad(0.05f, nearOut)) return
        drawProjectedAt(scope, nearOut[0], nearOut[1], playerZ, playerX, focalPx, camZ)
    }

    fun drawProjectedAt(
        scope: DrawScope,
        nearX: Float,
        nearY: Float,
        playerZ: Float,
        playerX: Float,
        focalPx: Float,
        camZ: Float
    ) {
        val nearPpm = focalPx / camZ
        var prevX = 0f
        var prevY = 0f
        var prevDist = -1f
        var prevValid = false

        for (step in 0 until capacity) {
            val idx = (head + step) % capacity
            val l = life[idx]
            if (l <= 0.02f) {
                prevValid = false
                continue
            }
            val distM = zWorld[idx] - playerZ
            if (distM in -28f..-0.05f) {
                // Directly behind rear tire: crisp receding perspective scratch ribbon
                val backFrac = (-distM / 28f).coerceIn(0f, 1f)
                val relX = (xNorm[idx] - playerX) * MetricDims.ROAD_HALF_W
                val sx = nearX + relX * nearPpm * (1f + backFrac * 0.22f)
                val sy = nearY + backFrac * 86f
                if (prevValid && abs(distM - prevDist) < 5.2f) {
                    val k = kind[idx].toInt()
                    val baseCol = trailColorFor(k)
                    val alphaBase = trailAlphaFor(k)
                    val widthPx = trailWidthPxFor(k) * (1f + backFrac * 0.35f)
                    val nearRamp = (backFrac * 6f).coerceIn(0.32f, 1f)
                    val a = (l * alphaBase * nearRamp * (1f - backFrac * 0.68f)).coerceIn(0f, 0.85f)
                    // Outer neon halo bloom
                    scope.drawLine(baseCol.copy(alpha = a * 0.34f), Offset(prevX, prevY), Offset(sx, sy), widthPx * 2.5f, cap = StrokeCap.Round)
                    // Primary laser ribbon
                    scope.drawLine(baseCol.copy(alpha = a), Offset(prevX, prevY), Offset(sx, sy), widthPx, cap = StrokeCap.Round)
                    // Crisp white plasma core + secondary edge rail
                    if (k >= 1) {
                        scope.drawLine(
                            Color.White.copy(alpha = a * 0.72f),
                            Offset(prevX, prevY),
                            Offset(sx, sy),
                            (widthPx * 0.32f).coerceAtLeast(1.2f),
                            cap = StrokeCap.Round
                        )
                        val edgeOff = widthPx * 1.1f
                        scope.drawLine(
                            Color(0xFFFF2A85).copy(alpha = a * 0.58f),
                            Offset(prevX + edgeOff, prevY),
                            Offset(sx + edgeOff, sy),
                            1.8f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                prevX = sx
                prevY = sy
                prevDist = distM
                prevValid = true
            } else {
                prevValid = false
            }
        }
    }

    private fun trailColorFor(k: Int): Color = when (k) {
        2 -> Color(0xFF00F0FF)
        1 -> Color(0xFFFF2A85)
        else -> Color(0xFF9D4EDD)
    }

    private fun trailAlphaFor(k: Int): Float = when (k) {
        2 -> 0.82f
        1 -> 0.64f
        else -> 0.56f
    }

    private fun trailWidthPxFor(k: Int): Float = when (k) {
        2 -> 8.2f
        1 -> 5.4f
        else -> 5.0f
    }
}
