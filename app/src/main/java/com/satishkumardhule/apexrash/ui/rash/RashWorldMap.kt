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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import kotlin.math.roundToInt

/**
 * Lightweight vector world map silhouettes cached once for 60 FPS rendering.
 * Scales effortlessly to 56+ global circuits with region filtering and crisp pin spacing.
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
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 8f), 0f) }
    val landStrokeStyle = remember { Stroke(width = 1.5f) }
    val arcStrokeStyle = remember(dashEffect) { Stroke(width = 1.6f, cap = StrokeCap.Round, pathEffect = dashEffect) }
    val pulseStrokeStyle = remember { Stroke(width = 2.4f) }
    val mapBgBrush = remember {
        Brush.verticalGradient(
            0f to Color(0xFF0A1424),
            0.5f to Color(0xFF0D1B2E),
            1f to Color(0xFF070E1A)
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "pinPulse")
    val pulseState = pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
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

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(mapBgBrush)
            .testTag("world_map_panel")
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val halfTouchPx = (24.dp.value * (wPx / maxWidth.value.coerceAtLeast(1f))).roundToInt()

        // Cached static map layer: continents, graticule, 56 circuit dots, route arcs & leader lines
        // Never reads pulseState, so only the animated ring Canvas redraws each frame.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    mapPaths.ensureBuilt(w, h)
                    val gridCol = Color(0x165CC8FF)
                    val landFill = Color(0xFF1A2D45)
                    val landStroke = Color(0xFF355C85)
                    val arcList = if (activeRegion == "ALL") interactivePins else visibleTracks
                    onDrawBehind {
                        // Lat/lon cartography graticule lines
                        for (gx in 1..5) {
                            val x = w * (gx / 6f)
                            drawLine(gridCol, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        }
                        for (gy in 1..3) {
                            val y = h * (gy / 4f)
                            drawLine(gridCol, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        }

                        // Vector continents with subtle lit coastline border
                        for (idx in 0 until mapPaths.landPaths.size) {
                            val p = mapPaths.landPaths[idx]
                            drawPath(p, color = landFill)
                            drawPath(p, color = landStroke, style = landStrokeStyle)
                        }

                        // Global faint dots showing ALL 56 world circuits!
                        for (idx in 0 until allTracks.size) {
                            val t = allTracks[idx]
                            val tx = t.mapX * w
                            val ty = t.mapY * h
                            val inRegion = activeRegion == "ALL" || t.worldRegion == activeRegion
                            val unlocked = trackRecords[t.index]?.unlocked == true
                            val dotCol = if (inRegion) t.accent else Color(0xFF6B85A1)
                            drawCircle(
                                color = dotCol.copy(alpha = if (inRegion) (if (unlocked) 0.78f else 0.38f) else 0.18f),
                                radius = if (inRegion) 3.8f else 2.4f,
                                center = Offset(tx, ty)
                            )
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
                                color = b.accent.copy(alpha = 0.36f),
                                style = arcStrokeStyle
                            )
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
                                    color = t.accent.copy(alpha = if (isSel) 0.9f else 0.40f),
                                    start = Offset(tx, ty),
                                    end = Offset(px, py),
                                    strokeWidth = if (isSel) 2.2f else 1.2f
                                )
                            }
                        }
                    }
                }
        )

        // Lightweight animated overlay redrawing only the selected pin's pulsing ring halo
        if (selTrack != null && interactivePins.any { it.index == selTrack.index }) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = pulseState.value
                val px = (selTrack.mapX + selTrack.pinOffsetX).coerceIn(0.06f, 0.94f) * size.width
                val py = (selTrack.mapY + selTrack.pinOffsetY).coerceIn(0.10f, 0.90f) * size.height
                drawCircle(
                    color = selTrack.accent.copy(alpha = (1f - p) * 0.72f),
                    radius = 14f + p * 28f,
                    center = Offset(px, py),
                    style = pulseStrokeStyle
                )
            }
        }

        // Crisp glass frame border highlighting the tactical globe
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0x405CC8FF)),
            modifier = Modifier.fillMaxSize()
        ) {}

        // Clean active counter badge inside top-left corner of map
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xC8080D16),
            border = BorderStroke(0.8.dp, Color(0x66FFCF6E)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 10.dp)
        ) {
            Text(
                text = if (activeRegion == "ALL") "${allTracks.size} GLOBAL TRACKS" else "$activeRegion • ${visibleTracks.size} TRACKS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    letterSpacing = 1.sp
                ),
                color = Color(0xFFFFCF6E),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }

        // Compact LHT / RHT legend pill inside top-right corner
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xC8080D16),
            border = BorderStroke(0.8.dp, Color(0x38FFFFFF)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 10.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF62E6FF)))
                Text("LHT", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp), color = Color(0xFF62E6FF))
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFFD166)))
                Text("RHT", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp), color = Color(0xFFFFD166))
            }
        }

        // Subtle floating callout near bottom-center showing currently previewed pin's city/country
        if (selTrack != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xD8080D16),
                border = BorderStroke(0.9.dp, selTrack.accent.copy(alpha = 0.78f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "${selTrack.country} • ${selTrack.regionLabel} • ${selTrack.drivingSideLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = selTrack.accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        // Interactive >=48dp tappable pins mapped to real world locations
        interactivePins.forEach { track ->
            val record = trackRecords[track.index] ?: TrackRecord(unlocked = track.index == 0)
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
                    color = if (isSelected) track.accent else if (record.unlocked) Color(0xE60B121D) else Color(0xCC11161F),
                    border = BorderStroke(
                        width = if (isSelected) 2.2.dp else 1.2.dp,
                        color = if (isSelected) Color.White else if (record.unlocked) track.accent else Color(0x559AA8B8)
                    ),
                    modifier = Modifier.size(if (isSelected) 28.dp else 21.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (record.unlocked) {
                            Text(
                                text = "${track.index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = if (isSelected) 10.sp else 8.sp
                                ),
                                color = if (isSelected) Color(0xFF0A0D12) else track.accent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked track ${track.index + 1}",
                                tint = Color(0xAAFFFFFF),
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
