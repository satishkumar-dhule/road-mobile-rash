package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashBorderBright
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import java.util.Locale
import kotlin.math.roundToInt

/** Crisp ISO-style 2-letter country badges that avoid missing emoji glyphs across devices/tests. */
internal fun trackCountryCode(country: String): String = when (country.uppercase(Locale.US)) {
    "ARGENTINA" -> "AR"
    "AUSTRALIA" -> "AU"
    "BOLIVIA" -> "BO"
    "BRAZIL" -> "BR"
    "CHILE" -> "CL"
    "CHINA" -> "CN"
    "COLOMBIA" -> "CO"
    "EGYPT" -> "EG"
    "FRANCE" -> "FR"
    "GERMANY" -> "DE"
    "INDIA" -> "IN"
    "INDONESIA" -> "ID"
    "ITALY" -> "IT"
    "JAPAN" -> "JP"
    "JORDAN" -> "JO"
    "MONGOLIA" -> "MN"
    "MOROCCO" -> "MA"
    "NAMIBIA" -> "NA"
    "NEW ZEALAND" -> "NZ"
    "NORWAY" -> "NO"
    "PERU" -> "PE"
    "ROMANIA" -> "RO"
    "S. AFRICA" -> "ZA"
    "S. KOREA" -> "KR"
    "SPAIN" -> "ES"
    "TAIWAN" -> "TW"
    "TANZANIA" -> "TZ"
    "THAILAND" -> "TH"
    "UAE" -> "AE"
    "UK" -> "GB"
    "USA" -> "US"
    "VIETNAM" -> "VN"
    else -> country.replace(".", "").replace(" ", "").take(2).uppercase(Locale.US)
}

/**
 * Lightweight vector world map silhouettes cached once for 60 FPS rendering.
 * Scales effortlessly to 56+ global circuits with region cluster clarity and electric beacon halos.
 */
private class WorldMapPaths {
    private var lastW = 0f
    private var lastH = 0f
    val landPaths: List<Path> = List(7) { Path() }

    private fun fillPoly(path: Path, w: Float, h: Float, pts: FloatArray) {
        path.reset()
        path.moveTo(pts[0] * w, pts[1] * h)
        var i = 2
        while (i < pts.size) {
            path.lineTo(pts[i] * w, pts[i + 1] * h)
            i += 2
        }
        path.close()
    }

    fun ensureBuilt(w: Float, h: Float) {
        if (lastW == w && lastH == h) return
        lastW = w
        lastH = h

        // 0: North America
        fillPoly(landPaths[0], w, h, floatArrayOf(
            0.05f, 0.21f, 0.14f, 0.16f, 0.27f, 0.17f, 0.31f, 0.25f,
            0.27f, 0.34f, 0.25f, 0.42f, 0.20f, 0.46f, 0.17f, 0.51f,
            0.14f, 0.46f, 0.09f, 0.39f, 0.06f, 0.30f
        ))
        // 1: South America
        fillPoly(landPaths[1], w, h, floatArrayOf(
            0.21f, 0.53f, 0.29f, 0.55f, 0.35f, 0.64f, 0.32f, 0.77f,
            0.27f, 0.89f, 0.24f, 0.84f, 0.21f, 0.67f
        ))
        // 2: Europe + Scandinavia
        fillPoly(landPaths[2], w, h, floatArrayOf(
            0.44f, 0.20f, 0.53f, 0.16f, 0.60f, 0.21f, 0.57f, 0.31f,
            0.50f, 0.33f, 0.45f, 0.31f, 0.43f, 0.25f
        ))
        // 3: Africa
        fillPoly(landPaths[3], w, h, floatArrayOf(
            0.44f, 0.37f, 0.54f, 0.36f, 0.60f, 0.45f, 0.61f, 0.58f,
            0.56f, 0.74f, 0.51f, 0.75f, 0.47f, 0.62f, 0.42f, 0.48f
        ))
        // 4: Asia + India peninsula
        fillPoly(landPaths[4], w, h, floatArrayOf(
            0.56f, 0.17f, 0.76f, 0.15f, 0.90f, 0.22f, 0.88f, 0.35f,
            0.82f, 0.46f, 0.76f, 0.47f, 0.73f, 0.43f, 0.71f, 0.53f,
            0.69f, 0.57f, 0.66f, 0.51f, 0.65f, 0.42f, 0.59f, 0.39f,
            0.55f, 0.30f
        ))
        // 5: Australia
        fillPoly(landPaths[5], w, h, floatArrayOf(
            0.79f, 0.63f, 0.90f, 0.64f, 0.93f, 0.74f, 0.86f, 0.79f,
            0.78f, 0.73f
        ))
        // 6: Greenland
        fillPoly(landPaths[6], w, h, floatArrayOf(
            0.34f, 0.08f, 0.42f, 0.07f, 0.43f, 0.16f, 0.36f, 0.18f
        ))
    }
}

@Composable
internal fun RashWorldMapPanel(
    allTracks: List<RashTrack>,
    visibleTracks: List<RashTrack>,
    trackRecords: Map<Int, TrackRecord>,
    selectedTrackIndex: Int,
    activeRegion: String,
    onPreviewTrack: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val mapPaths = remember { WorldMapPaths() }
    val arcPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f) }
    val equatorDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 10f), 0f) }
    val landStrokeStyle = remember { Stroke(width = 1.6f) }
    val landGlowStroke = remember { Stroke(width = 4.0f) }
    val arcStrokeStyle = remember(dashEffect) {
        Stroke(width = 1.8f, cap = StrokeCap.Round, pathEffect = dashEffect)
    }
    val pulsePrimaryStroke = remember { Stroke(width = 2.6f) }
    val pulseSecondaryStroke = remember { Stroke(width = 1.6f) }
    val mapBgBrush = remember {
        Brush.verticalGradient(
            0f to Color(0xFF0A0C0F),
            0.48f to Color(0xFF101318),
            1f to RashVoid
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "pinPulse")
    val pulseState = pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseVal"
    )

    // Keep interactive pin overlays clean: show up to 10 key pins in ALL view, all pins inside filtered regions
    val interactivePins = remember(visibleTracks, activeRegion, selectedTrackIndex) {
        if (activeRegion != "ALL") visibleTracks
        else {
            val base = visibleTracks.filter { it.index < 6 || it.index % 6 == 0 }
            val sel = visibleTracks.firstOrNull { it.index == selectedTrackIndex }
            if (sel != null && base.none { it.index == sel.index }) base + sel else base
        }
    }
    val selTrack = remember(allTracks, selectedTrackIndex) {
        allTracks.firstOrNull { it.index == selectedTrackIndex }
    }
    val isSelInteractive = remember(selTrack, interactivePins) {
        selTrack != null && interactivePins.any { it.index == selTrack.index }
    }
    val halfTouchPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    val shape = remember { CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp) }

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(mapBgBrush)
            .testTag("world_map_panel")
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Cached static map layer: continents, graticule, atmospheric wash, 56 circuit dots, route arcs & leader lines.
        // Never reads pulseState, so only the lightweight beacon Canvas redraws each frame.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    mapPaths.ensureBuilt(w, h)
                    val gridCol = Color.White.copy(alpha = 0.055f)
                    val equatorCol = RashCyanSoft.copy(alpha = 0.14f)
                    val landFill = Color(0xFF1B1F27)
                    val landGlow = Color.White.copy(alpha = 0.05f)
                    val landStroke = Color.White.copy(alpha = 0.24f)
                    val mutedDot = Color(0xFF525866)
                    val centerGlow = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(w * 0.50f, h * 0.46f),
                        radius = w * 0.58f
                    )
                    val arcList = if (activeRegion == "ALL") interactivePins else visibleTracks
                    onDrawBehind {
                        // Subtle radial atmospheric glow for visual depth
                        drawRect(brush = centerGlow)

                        // Lat/lon cartography graticule lines + dashed equator
                        for (gx in 1..5) {
                            val x = w * (gx / 6f)
                            drawLine(gridCol, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        }
                        for (gy in 1..3) {
                            val y = h * (gy / 4f)
                            drawLine(
                                color = if (gy == 2) equatorCol else gridCol,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = if (gy == 2) 1.2f else 1f,
                                pathEffect = if (gy == 2) equatorDash else null
                            )
                        }

                        // Vector continents with soft cyan coastline halo
                        for (idx in 0 until mapPaths.landPaths.size) {
                            val p = mapPaths.landPaths[idx]
                            drawPath(p, color = landGlow, style = landGlowStroke)
                            drawPath(p, color = landFill)
                            drawPath(p, color = landStroke, style = landStrokeStyle)
                        }

                        // Circuit route arcs linking visible tracks sequentially
                        for (i in 0 until arcList.lastIndex) {
                            val a = arcList[i]
                            val b = arcList[i + 1]
                            val ax = a.mapX * w
                            val ay = a.mapY * h
                            val bx = b.mapX * w
                            val by = b.mapY * h
                            val cx = (ax + bx) * 0.5f
                            val cy = minOf(ay, by) - h * 0.08f
                            arcPath.reset()
                            arcPath.moveTo(ax, ay)
                            arcPath.quadraticTo(cx, cy, bx, by)
                            drawPath(
                                arcPath,
                                color = b.accent.copy(alpha = 0.40f),
                                style = arcStrokeStyle
                            )
                        }

                        // Global dots showing ALL 56 world circuits with crisp region cluster contrast
                        for (idx in 0 until allTracks.size) {
                            val t = allTracks[idx]
                            val tx = t.mapX * w
                            val ty = t.mapY * h
                            val inRegion = activeRegion == "ALL" || t.worldRegion == activeRegion
                            val unlocked = trackRecords[t.index]?.unlocked == true
                            if (inRegion) {
                                val dotCol = t.accent
                                if (unlocked) {
                                    drawCircle(
                                        color = dotCol.copy(alpha = 0.24f),
                                        radius = 7.8f,
                                        center = Offset(tx, ty)
                                    )
                                }
                                drawCircle(
                                    color = dotCol.copy(alpha = if (unlocked) 0.92f else 0.44f),
                                    radius = if (unlocked) 4.1f else 3.2f,
                                    center = Offset(tx, ty)
                                )
                            } else {
                                drawCircle(
                                    color = mutedDot.copy(alpha = 0.24f),
                                    radius = 2.2f,
                                    center = Offset(tx, ty)
                                )
                            }
                        }

                        // Static leader lines from dot coordinates to offset pins
                        for (idx in 0 until interactivePins.size) {
                            val t = interactivePins[idx]
                            if (t.pinOffsetX != 0f || t.pinOffsetY != 0f) {
                                val tx = t.mapX * w
                                val ty = t.mapY * h
                                val px = (t.mapX + t.pinOffsetX).coerceIn(0.06f, 0.94f) * w
                                val py = (t.mapY + t.pinOffsetY).coerceIn(0.10f, 0.90f) * h
                                val isSel = t.index == selectedTrackIndex
                                drawLine(
                                    color = t.accent.copy(alpha = if (isSel) 0.95f else 0.44f),
                                    start = Offset(tx, ty),
                                    end = Offset(px, py),
                                    strokeWidth = if (isSel) 2.4f else 1.2f
                                )
                            }
                        }
                    }
                }
        )

        // Lightweight isolated animated overlay redrawing ONLY the selected track's dual beacon halo
        if (selTrack != null && isSelInteractive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p1 = pulseState.value
                val p2 = (p1 + 0.5f) % 1f
                val px = (selTrack.mapX + selTrack.pinOffsetX).coerceIn(0.06f, 0.94f) * size.width
                val py = (selTrack.mapY + selTrack.pinOffsetY).coerceIn(0.10f, 0.90f) * size.height
                val center = Offset(px, py)
                val beaconColor = selTrack.accent

                // Soft glowing core halo
                drawCircle(
                    color = beaconColor.copy(alpha = 0.18f + (1f - p1) * 0.12f),
                    radius = 22f,
                    center = center
                )
                // Primary expanding pulse ring
                drawCircle(
                    color = beaconColor.copy(alpha = (1f - p1) * 0.80f),
                    radius = 15f + p1 * 30f,
                    center = center,
                    style = pulsePrimaryStroke
                )
                // Trailing secondary electric cyan/accent ring
                drawCircle(
                    color = RashCyan.copy(alpha = (1f - p2) * 0.50f),
                    radius = 14f + p2 * 26f,
                    center = center,
                    style = pulseSecondaryStroke
                )
            }
        }

        // Crisp subtle hairline map frame border
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxSize()
        ) {}

        // Compact active count pill (top-left)
        Surface(
            shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
            color = RashVoid.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = RashGold,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (activeRegion == "ALL") "${allTracks.size} TRACKS" else "$activeRegion ${visibleTracks.size}",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = RashGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Intuitive arrow-based traffic side legend (top-right, no raw LHT/RHT jargon)
        Surface(
            shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
            color = RashVoid.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 8.dp, top = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Keep left",
                    tint = RashCyan,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "L",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = RashCyan,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(1.dp, 10.dp)
                        .background(RashBorderBright.copy(alpha = 0.55f))
                )
                Text(
                    text = "R",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = RashGold,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Keep right",
                    tint = RashGold,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        // Compact floating callout showing selected pin's country code, region & driving arrow
        if (selTrack != null) {
            val sideColor = if (selTrack.isLeftHandTraffic) RashCyan else RashGold
            val sideIcon = if (selTrack.isLeftHandTraffic) {
                Icons.AutoMirrored.Rounded.ArrowBack
            } else {
                Icons.AutoMirrored.Rounded.ArrowForward
            }
            val code = remember(selTrack.country) { trackCountryCode(selTrack.country) }
            Surface(
                shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                color = RashVoid.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, selTrack.accent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 8.dp)
                    .widthIn(max = maxWidth - 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(selTrack.accent)
                    )
                    Text(
                        text = if (selTrack.regionLabel.isNotBlank()) "$code • ${selTrack.regionLabel}" else code,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = selTrack.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = sideIcon,
                        contentDescription = if (selTrack.isLeftHandTraffic) "Keep left" else "Keep right",
                        tint = sideColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Interactive >=48dp tappable pins mapped to real world locations
        interactivePins.forEach { track ->
            val record = trackRecords[track.index] ?: TrackRecord(unlocked = true)
            val isSelected = track.index == selectedTrackIndex
            val cx = ((track.mapX + track.pinOffsetX).coerceIn(0.06f, 0.94f) * wPx).roundToInt()
            val cy = ((track.mapY + track.pinOffsetY).coerceIn(0.10f, 0.90f) * hPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(cx - halfTouchPx, cy - halfTouchPx) }
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onPreviewTrack(track.index) }
                    .testTag("map_pin_${track.index + 1}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        isSelected -> track.accent
                        record.unlocked -> RashVoid.copy(alpha = 0.92f)
                        else -> Color(0xEC161B24)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.2.dp else 1.4.dp,
                        color = when {
                            isSelected -> Color.White
                            record.unlocked -> track.accent.copy(alpha = 0.92f)
                            else -> Color(0x9994A3B8)
                        }
                    ),
                    modifier = Modifier.size(if (isSelected) 28.dp else 21.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (record.unlocked) {
                            Text(
                                text = "${track.index + 1}",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = if (isSelected) 11.sp else 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isSelected) RashNitroInk else track.accent,
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked track ${track.index + 1}",
                                tint = Color(0xCCCBD5E1),
                                modifier = Modifier.size(if (isSelected) 12.dp else 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
