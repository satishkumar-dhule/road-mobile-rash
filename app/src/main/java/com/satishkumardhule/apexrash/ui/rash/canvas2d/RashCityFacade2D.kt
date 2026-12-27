package com.satishkumardhule.apexrash.ui.rash.canvas2d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.satishkumardhule.apexrash.rash.RashPropKind
import kotlin.math.roundToInt

/**
 * Renders photorealistic 2.5D Manhattan skyscraper facades (glass curtain-wall, art-deco
 * limestone, and cyberpunk neon) flanking the curved highway with grounded sidewalks,
 * rooftop penthouses/spires, neon accents, and wet-avenue planar reflections.
 */
private val NIGHT_FACADE_FILTER = ColorFilter.tint(Color(0xFF9EB4D8), BlendMode.Modulate)
private val DAY_FACADE_FILTER = ColorFilter.tint(Color(0xFFFFE4C4), BlendMode.Modulate) // warm golden-hour sunlight matching Manhattan sky
private val REFL_FADE_30 = Color(0xFF101620).copy(alpha = 0.30f)
private val REFL_FADE_65 = Color(0xFF101620).copy(alpha = 0.65f)
private val REFL_FADE_90 = Color(0xFF101620).copy(alpha = 0.90f)

internal fun DrawScope.drawCityFacade2D(
    roadCenterX: Float,
    screenY: Float,
    ppmBase: Float,
    side: Int,
    kind: RashPropKind,
    propScale: Float,
    segIndex: Int,
    isNight: Boolean,
    wetAsphalt: Boolean,
    fogColor: Color,
    distM: Float,
    facadeGlass: ImageBitmap,
    facadeArtDeco: ImageBitmap,
    facadeCyber: ImageBitmap
) {
    if (ppmBase < 0.72f) return
    val s = propScale.coerceIn(0.84f, 1.38f)

    val tex: ImageBitmap
    val wM: Float
    val hM: Float
    when (kind) {
        RashPropKind.SKYSCRAPER_GLASS -> { tex = facadeGlass; wM = 11.2f * s; hM = 40f * s }
        RashPropKind.SKYSCRAPER_TOWER -> { tex = facadeArtDeco; wM = 9.8f * s; hM = 34f * s }
        RashPropKind.BUILDING_COMMERCIAL -> { tex = facadeArtDeco; wM = 9.6f * s; hM = 20f * s }
        RashPropKind.BUILDING_NEON -> { tex = facadeCyber; wM = 10.6f * s; hM = 36f * s }
        else -> return
    }

    val drawW = (wM * ppmBase).coerceAtLeast(8f)
    val drawH = (hM * ppmBase).coerceAtLeast(16f)
    val edgeOffsetM = 9.0f
    val innerX = roadCenterX + side * edgeOffsetM * ppmBase
    val leftPx = if (side > 0) innerX else innerX - drawW
    val topPx = screenY - drawH
    val texW = tex.width
    val texH = tex.height
    val dstLeftInt = leftPx.roundToInt()
    val dstWInt = drawW.roundToInt().coerceAtLeast(1)

    // Exponential Beer-Lambert aerial perspective haze matching road & vehicle depth scattering
    val fogFrac = RashAtmosphericOptics.aerialScattering(
        distM = distM,
        startM = 58f,
        density = if (isNight) 0.0046f else 0.0040f,
        maxFog = 0.78f
    )
    val shadeTint = when {
        kind == RashPropKind.BUILDING_NEON -> null
        isNight -> NIGHT_FACADE_FILTER
        else -> DAY_FACADE_FILTER
    }

    // 1. Inverted planar reflection strictly on wet/night avenues & close foreground (zero-alloc fade bands)
    if (wetAsphalt && ppmBase > 2.0f && distM < 150f) {
        val reflH = (drawH * 0.16f).coerceAtMost(78f)
        val reflAlpha = ((1f - fogFrac) * 0.20f).coerceIn(0f, 0.20f)
        val tileSrcH = (texH * (reflH / drawW).coerceIn(0.25f, 1f)).roundToInt().coerceIn(1, texH)
        withTransform({
            scale(scaleX = 1f, scaleY = -1f, pivot = Offset(leftPx + drawW * 0.5f, screenY))
        }) {
            drawImage(
                image = tex,
                srcOffset = IntOffset(0, texH - tileSrcH),
                srcSize = IntSize(texW, tileSrcH),
                dstOffset = IntOffset(dstLeftInt, (screenY - reflH).roundToInt()),
                dstSize = IntSize(dstWInt, reflH.roundToInt().coerceAtLeast(1)),
                alpha = reflAlpha,
                filterQuality = FilterQuality.Low
            )
        }
        drawRect(REFL_FADE_30, Offset(leftPx, screenY), Size(drawW, reflH * 0.45f))
        drawRect(REFL_FADE_65, Offset(leftPx, screenY + reflH * 0.45f), Size(drawW, reflH * 0.30f))
        drawRect(REFL_FADE_90, Offset(leftPx, screenY + reflH * 0.75f), Size(drawW, reflH * 0.25f))
    }

    // 2. Crisp un-stretched tiled skyscraper facade (true 1:1 architectural window proportions — no vertical stretching!)
    val tileH = drawW.coerceAtLeast(8f)
    var curBottom = screenY
    var remainingH = drawH
    var tileIdx = 0
    while (remainingH > 0.5f && tileIdx < 6) {
        val segH = remainingH.coerceAtMost(tileH)
        val srcH = (texH * (segH / tileH)).roundToInt().coerceIn(1, texH)
        val dstY = curBottom - segH
        drawImage(
            image = tex,
            srcOffset = IntOffset(0, texH - srcH),
            srcSize = IntSize(texW, srcH),
            dstOffset = IntOffset(dstLeftInt, dstY.roundToInt()),
            dstSize = IntSize(dstWInt, segH.roundToInt().coerceAtLeast(1)),
            colorFilter = shadeTint,
            filterQuality = FilterQuality.Medium
        )
        curBottom -= segH
        remainingH -= segH
        tileIdx++
    }

    // 3. Subtle street-facing architectural shadow + directional sunlight edge highlight (replaces flat boxy slab)
    val rimW = (drawW * 0.10f).coerceIn(2f, 12f)
    val shadowSideX = if (side > 0) leftPx else leftPx + drawW - rimW
    drawRect(
        color = Color(0xFF0A0F18).copy(alpha = if (isNight) 0.52f else 0.36f),
        topLeft = Offset(shadowSideX, topPx),
        size = Size(rimW, drawH)
    )
    if (!isNight) {
        // Warm golden-hour sunlit edge kiss from the right-center horizon sun
        val sunRimX = if (side < 0) leftPx + drawW - (rimW * 0.35f) else leftPx
        drawRect(
            color = Color(0xFFFFCF86).copy(alpha = 0.24f * (1f - fogFrac)),
            topLeft = Offset(sunRimX, topPx),
            size = Size((rimW * 0.35f).coerceAtLeast(1.2f), drawH)
        )
    }

    // 4. Soft street-level ambient occlusion shadow + concrete curb plinth grounding the building onto the sidewalk
    val plinthH = (2.1f * ppmBase).coerceIn(2f, 10f)
    drawRect(
        color = Color(0xFF080B10).copy(alpha = if (isNight) 0.72f else 0.58f),
        topLeft = Offset(leftPx - 1f, screenY - plinthH),
        size = Size(drawW + 2f, plinthH + 1.5f)
    )
    // Soft cast shadow spilling across the sidewalk apron beneath the tower
    val apronOff = if (side > 0) -drawW * 0.12f else 0f
    drawRect(
        color = Color(0x3806080D),
        topLeft = Offset(leftPx + apronOff, screenY),
        size = Size(drawW * 1.12f, (3.2f * ppmBase).coerceIn(2f, 14f))
    )

    // 5. Rooftop parapet cap, art-deco crown setback & slender spire with aviation beacon
    val parapetH = (3.0f * (ppmBase / 10f)).coerceIn(1.8f, 6.5f)
    drawRect(
        color = if (isNight) Color(0xFF101624) else Color(0xFF28303D),
        topLeft = Offset(leftPx - 0.5f, topPx - parapetH * 0.5f),
        size = Size(drawW + 1f, parapetH)
    )
    if (kind == RashPropKind.SKYSCRAPER_TOWER && drawW > 18f) {
        val crownW = drawW * 0.56f
        val crownH = (drawH * 0.10f).coerceIn(6f, 24f)
        drawRect(
            color = if (isNight) Color(0xFF141B29) else Color(0xFF363E4B),
            topLeft = Offset(leftPx + (drawW - crownW) * 0.5f, topPx - crownH),
            size = Size(crownW, crownH)
        )
    }
    if (kind == RashPropKind.SKYSCRAPER_TOWER || kind == RashPropKind.SKYSCRAPER_GLASS) {
        val spireX = leftPx + drawW * 0.5f
        val spireH = (drawH * 0.14f).coerceIn(6f, 40f)
        drawLine(
            color = Color(0xFF9FB0C8).copy(alpha = 0.72f * (1f - fogFrac * 0.6f)),
            start = Offset(spireX, topPx),
            end = Offset(spireX, topPx - spireH),
            strokeWidth = (ppmBase * 0.10f).coerceIn(1f, 2.5f)
        )
        drawCircle(
            color = Color(0xFFFF2442).copy(alpha = if (isNight) 0.85f else 0.45f),
            radius = (ppmBase * 0.22f).coerceIn(1.4f, 3.8f),
            center = Offset(spireX, topPx - spireH)
        )
    }

    // 6. Dual-tone cyberpunk neon edge strips + glowing outer halo on city towers
    if (kind == RashPropKind.BUILDING_NEON || (isNight && segIndex % 2 == 0)) {
        val neonCol = if (segIndex % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF2A85)
        val stripW = (ppmBase * 0.22f).coerceIn(1.5f, 4.5f)
        val stripX = if (side > 0) leftPx + 1.5f else leftPx + drawW - stripW - 1.5f
        val alphaNeon = (if (kind == RashPropKind.BUILDING_NEON) 0.88f else 0.54f) * (1f - fogFrac * 0.52f)
        // Wide soft glow halo + razor-crisp hot core
        drawRect(
            color = neonCol.copy(alpha = alphaNeon * 0.24f),
            topLeft = Offset(stripX - stripW * 1.4f, topPx + 2f),
            size = Size(stripW * 3.8f, drawH - 2f)
        )
        drawRect(
            color = neonCol.copy(alpha = alphaNeon),
            topLeft = Offset(stripX, topPx + 2f),
            size = Size(stripW, drawH - 2f)
        )
        // Wet-sidewalk neon light spill pool grounding the tower
        if (ppmBase > 2.2f) {
            drawRect(
                color = neonCol.copy(alpha = alphaNeon * 0.14f),
                topLeft = Offset(leftPx, screenY),
                size = Size(drawW, (4.0f * ppmBase).coerceIn(3f, 16f))
            )
        }
    }

    // 7. Storefront canopy glow (amber/cyan cyber awnings on commercial blocks)
    if (kind == RashPropKind.BUILDING_COMMERCIAL) {
        val awH = (3.2f * ppmBase).coerceIn(3f, 22f)
        val awCol = if (isNight && segIndex % 3 == 0) Color(0xFF00F0FF) else Color(0xFFFFD23F)
        drawRect(
            color = awCol.copy(alpha = (if (isNight) 0.42f else 0.20f) * (1f - fogFrac * 0.58f)),
            topLeft = Offset(leftPx, screenY - awH),
            size = Size(drawW, awH)
        )
    }

    // 8. Aerial-perspective haze glaze fusing far towers seamlessly into the sky horizon
    if (fogFrac > 0.03f) {
        drawRect(
            color = fogColor.copy(alpha = fogFrac),
            topLeft = Offset(leftPx, topPx),
            size = Size(drawW, drawH)
        )
    }
}
