package com.satishkumardhule.apexrash.ui.rash.canvas2d

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import com.satishkumardhule.apexrash.rash.NitroPickup
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RivalRider
import com.satishkumardhule.apexrash.rash.RoadHazard
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.TrafficCar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val DEPTH_PROP = 0
internal const val DEPTH_CHEVRON = 1
internal const val DEPTH_GANTRY = 2
internal const val DEPTH_CAR = 3
internal const val DEPTH_RIVAL = 4
internal const val DEPTH_HAZARD = 5
internal const val DEPTH_PICKUP = 6

/**
 * Decode opaque 3-channel nodpi JPEGs (skyboxes, posters, skyscraper facades) as RGB_565
 * to halve texture RAM. NEVER use this helper for transparent PNG sprites!
 */
internal fun decodeOpaqueRgb565(res: Resources, resId: Int): ImageBitmap {
    val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.RGB_565
        inScaled = false
    }
    return BitmapFactory.decodeResource(res, resId, opts)?.asImageBitmap()
        ?: ImageBitmap.imageResource(res, resId)
}

internal class MetricNode {
    var segIndex: Int = 0
    var distM: Float = 0f
    var zRel: Float = 0f
    var roadCenterX: Float = 0f
    var screenY: Float = 0f
    var roadHalfW: Float = 0f
    var ppm: Float = 0f

    fun set(
        segIndex: Int,
        distM: Float,
        zRel: Float,
        roadCenterX: Float,
        screenY: Float,
        roadHalfW: Float,
        ppm: Float
    ) {
        this.segIndex = segIndex
        this.distM = distM
        this.zRel = zRel
        this.roadCenterX = roadCenterX
        this.screenY = screenY
        this.roadHalfW = roadHalfW
        this.ppm = ppm
    }
}

internal class MetricNodePool(initialCap: Int = 64) {
    private val items = ArrayList<MetricNode>(initialCap)
    var count: Int = 0
        private set

    val lastIndex: Int get() = count - 1

    fun clear() {
        count = 0
    }

    fun get(index: Int): MetricNode = items[index]

    fun add(
        segIndex: Int,
        distM: Float,
        zRel: Float,
        roadCenterX: Float,
        screenY: Float,
        roadHalfW: Float,
        ppm: Float
    ) {
        val node = if (count < items.size) {
            items[count]
        } else {
            MetricNode().also { items.add(it) }
        }
        node.set(segIndex, distM, zRel, roadCenterX, screenY, roadHalfW, ppm)
        count++
    }
}

internal class DepthSlot {
    var distM: Float = 0f
    var kind: Int = 0
    var node: MetricNode? = null
    var side: Int = 0
    var propKind: RashPropKind = RashPropKind.NONE
    var propScale: Float = 1f
    var accent: Color = Color.Unspecified
    var checkered: Boolean = false
    var car: TrafficCar? = null
    var rival: RivalRider? = null
    var hazard: RoadHazard? = null
    var pickup: NitroPickup? = null
}

internal class DepthQueue(initialCap: Int = 128) {
    private val slots = ArrayList<DepthSlot>(initialCap)
    var count: Int = 0
        private set

    fun clear() {
        count = 0
    }

    fun get(index: Int): DepthSlot = slots[index]

    private fun acquire(): DepthSlot {
        val slot = if (count < slots.size) {
            slots[count]
        } else {
            DepthSlot().also { slots.add(it) }
        }
        count++
        return slot
    }

    fun addProp(distM: Float, node: MetricNode, side: Int, kind: RashPropKind, propScale: Float, bbColor: Color) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_PROP; s.node = node; s.side = side
        s.propKind = kind; s.propScale = propScale; s.accent = bbColor
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addChevron(distM: Float, node: MetricNode, side: Int) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_CHEVRON; s.node = node; s.side = side
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addGantry(distM: Float, node: MetricNode, accent: Color, checkered: Boolean) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_GANTRY; s.node = node; s.accent = accent; s.checkered = checkered
        s.car = null; s.rival = null; s.hazard = null
    }

    fun addCar(distM: Float, car: TrafficCar) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_CAR; s.car = car
        s.node = null; s.rival = null; s.hazard = null
    }

    fun addRival(distM: Float, rival: RivalRider) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_RIVAL; s.rival = rival
        s.node = null; s.car = null; s.hazard = null
    }

    fun addHazard(distM: Float, hazard: RoadHazard) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_HAZARD; s.hazard = hazard
        s.node = null; s.car = null; s.rival = null; s.pickup = null
    }

    fun addPickup(distM: Float, pickup: NitroPickup) {
        val s = acquire()
        s.distM = distM; s.kind = DEPTH_PICKUP; s.pickup = pickup
        s.node = null; s.car = null; s.rival = null; s.hazard = null
    }

    // In-place insertion sort descending by distM (zero allocations; fast on ~50-100 slots)
    fun sortDescending() {
        for (i in 1 until count) {
            val key = slots[i]
            val keyDist = key.distM
            var j = i - 1
            while (j >= 0 && slots[j].distM < keyDist) {
                slots[j + 1] = slots[j]
                j--
            }
            slots[j + 1] = key
        }
    }
}

internal class CanvasScreenCache {
    val threatStroke = Stroke(width = 5f, cap = StrokeCap.Round)
    val wetReflPoliceRed = Brush.verticalGradient(listOf(Color(0x55FF2442), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflPoliceBlue = Brush.verticalGradient(listOf(Color(0x552B8CFF), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflOncoming = Brush.verticalGradient(listOf(Color(0x78FFF4C8), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflCarTail = Brush.verticalGradient(listOf(Color(0x55FF2E2E), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflCopBike = Brush.verticalGradient(listOf(Color(0x444DABF7), Color.Transparent), startY = 0f, endY = 1f)
    val wetReflRivalBike = Brush.verticalGradient(listOf(Color(0x44FF3636), Color.Transparent), startY = 0f, endY = 1f)
    val sirenRedBrush = Brush.horizontalGradient(
        0f to Color(0xFFFF2E4C),
        0.24f to Color.Transparent,
        0.76f to Color.Transparent,
        1f to Color(0xFFFF2E4C)
    )
    val sirenBlueBrush = Brush.horizontalGradient(
        0f to Color(0xFF2980FF),
        0.24f to Color.Transparent,
        0.76f to Color.Transparent,
        1f to Color(0xFF2980FF)
    )
    val lightningBrush = Brush.verticalGradient(
        0f to Color(0xFFD6EEFF),
        0.5f to Color(0x6EB3E0FF),
        1f to Color.Transparent
    )
    val headlightNightBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.65f to Color(0xFFFFF4D2).copy(alpha = 0.10f),
        1.0f to Color(0xFFFFF9E6).copy(alpha = 0.16f),
        startY = 0f,
        endY = 1f
    )
    val headlightTunnelBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.65f to Color(0xFFFFF4D2).copy(alpha = 0.14f),
        1.0f to Color(0xFFFFF9E6).copy(alpha = 0.22f),
        startY = 0f,
        endY = 1f
    )

    private var lastW = -1f
    private var lastH = -1f
    var tunnelVignette: Brush? = null
        private set
    var lensVignette: Brush? = null
        private set
    var lowHpVignette: Brush? = null
        private set
    var speedVignetteCarbon: Brush? = null
        private set
    var speedVignetteNitro: Brush? = null
        private set

    val streakCos22 = FloatArray(22) { si ->
        val ang = (si.toFloat() / 22f) * (PI.toFloat() * 2f) + (si % 3) * 0.09f
        cos(ang)
    }
    val streakSin22 = FloatArray(22) { si ->
        val ang = (si.toFloat() / 22f) * (PI.toFloat() * 2f) + (si % 3) * 0.09f
        sin(ang)
    }
    val streakCos14 = FloatArray(14) { si ->
        val ang = (si.toFloat() / 14f) * (PI.toFloat() * 2f) + (si % 3) * 0.09f
        cos(ang)
    }
    val streakSin14 = FloatArray(14) { si ->
        val ang = (si.toFloat() / 14f) * (PI.toFloat() * 2f) + (si % 3) * 0.09f
        sin(ang)
    }
    private val pickupRingStrokes = Array(7) { idx -> Stroke(width = 1.5f + idx * 0.5f) }

    fun pickupRingStroke(ppm: Float): Stroke {
        val w = (ppm * 0.13f).coerceIn(1.5f, 4.4f)
        val idx = ((w - 1.5f) / 0.5f).toInt().coerceIn(0, pickupRingStrokes.lastIndex)
        return pickupRingStrokes[idx]
    }

    fun ensureSizeBrushes(w: Float, h: Float) {
        if (w == lastW && h == lastH) return
        lastW = w
        lastH = h
        val center = Offset(w * 0.5f, h * 0.48f)
        val maxDim = maxOf(w, h)
        tunnelVignette = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.58f to Color(0x550C0A08),
            1.0f to Color(0xBB080705),
            center = center,
            radius = maxDim * 0.65f
        )
        lensVignette = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.62f to Color.Transparent,
            1.0f to Color(0x4205080F),
            center = center,
            radius = maxDim * 0.74f
        )
        lowHpVignette = Brush.radialGradient(
            0.45f to Color.Transparent,
            1.0f to Color(0xFFFF1E2D),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxDim * 0.68f
        )
        speedVignetteCarbon = Brush.radialGradient(
            0.40f to Color.Transparent,
            0.80f to Color(0x38080907),
            1.0f to Color(0x7A080907),
            center = Offset(w * 0.5f, h * 0.50f),
            radius = maxDim * 0.72f
        )
        speedVignetteNitro = Brush.radialGradient(
            0.40f to Color.Transparent,
            0.80f to Color(0x38003B44),
            1.0f to Color(0x7A003B44),
            center = Offset(w * 0.5f, h * 0.50f),
            radius = maxDim * 0.72f
        )
    }
}

internal fun findForkAt(forks: List<RouteForkZone>, z: Float): RouteForkZone? {
    for (i in 0 until forks.size) {
        val f = forks[i]
        if (z >= f.startZ && z < f.endZ) return f
    }
    return null
}

internal fun findApproachFork(forks: List<RouteForkZone>, segLen: Float, segIndex: Int): RouteForkZone? {
    for (i in 0 until forks.size) {
        val f = forks[i]
        if ((f.startZ / segLen).toInt() - 2 == segIndex) return f
    }
    return null
}
