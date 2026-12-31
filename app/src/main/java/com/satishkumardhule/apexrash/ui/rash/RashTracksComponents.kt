package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale

@Composable
internal fun TrackCard(
    track: RashTrack,
    record: TrackRecord,
    isSelected: Boolean,
    showLockHint: Boolean,
    onClick: () -> Unit
) {
    val skyRes = skyResForTrack(track)
    val iso = remember(track.country) { trackCountryCode(track.country) }
    val weatherMeta = remember(track.biome.weather) { weatherBadgeMeta(track.biome.weather) }
    val surfaceMeta = remember(track.surfaceLabel) { surfaceBadgeMeta(track.surfaceLabel) }
    val prize = remember(track.index) { RashCatalog.effectivePrize(track) }
    val isBoss = remember(track.index) { RashCatalog.isBossTrack(track.index) }
    val tierColor = difficultyColor(track.difficultyTier)

    Surface(
        onClick = onClick,
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
        color = if (record.unlocked) RashSurface.copy(alpha = 0.94f) else Color(0xCC0D0F13),
        border = BorderStroke(
            width = if (isSelected) 1.4.dp else 1.dp,
            color = when {
                showLockHint -> RashGold.copy(alpha = 0.85f)
                isSelected && record.unlocked -> track.accent.copy(alpha = 0.92f)
                record.unlocked -> RashBorder
                else -> Color(0x1EFFFFFF)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .alpha(if (record.unlocked) 1f else 0.72f)
        ) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().alpha(if (record.unlocked) 0.24f else 0.10f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color(0xEE090A0C),
                            0.65f to Color(0xCC111317),
                            1f to Color(0x9E111317)
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(if (record.unlocked) tierColor else TextMuted.copy(alpha = 0.45f))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (record.unlocked) tierColor else TextMuted)
                        )
                        Text(
                            text = "${track.index + 1}",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                            color = TextMuted,
                            maxLines = 1
                        )
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isBoss) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Boss track",
                                tint = RashGold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Surface(
                            shape = CutCornerShape(topEnd = 4.dp, bottomStart = 4.dp),
                            color = RashSurfaceElevated,
                            border = BorderStroke(0.8.dp, track.accent.copy(alpha = 0.48f))
                        ) {
                            Text(
                                text = iso,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp
                                ),
                                color = track.accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = weatherMeta.icon,
                            contentDescription = weatherMeta.label,
                            tint = weatherMeta.color,
                            modifier = Modifier.size(13.dp)
                        )
                        Icon(
                            imageVector = surfaceMeta.icon,
                            contentDescription = surfaceMeta.label,
                            tint = surfaceMeta.color,
                            modifier = Modifier.size(13.dp)
                        )
                        KeepSideBadge(isLeftHandTraffic = track.isLeftHandTraffic, compact = true)
                        HeatFlameRow(tier = track.difficultyTier, iconSize = 10)
                        Spacer(modifier = Modifier.weight(1f))
                        if (showLockHint || !record.unlocked) {
                            Text(
                                text = "Top 3 Prev",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (showLockHint) RashGold else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (record.bestPlace > 0) {
                            Text(
                                text = "${placeLabel(record.bestPlace)} • ★${record.stars}",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 10.sp
                                ),
                                color = if (record.stars >= 3) RashGold else RashGreen,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "$$prize",
                            style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                            color = RashGold,
                            maxLines = 1
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(end = 9.dp)
                        .size(38.dp)
                        .clip(CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp))
                        .background(
                            if (record.unlocked) track.accent.copy(alpha = 0.22f)
                            else RashSurfaceElevated
                        )
                        .then(
                            if (record.unlocked) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(track.accent.copy(alpha = 0.30f), Color.Transparent)
                                    )
                                )
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        contentDescription = if (record.unlocked) "Race track" else "Locked",
                        tint = if (record.unlocked) track.accent else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun KeepSideBadge(
    isLeftHandTraffic: Boolean,
    compact: Boolean
) {
    val accent = if (isLeftHandTraffic) RashCyan else RashGold
    val surface = if (isLeftHandTraffic) RashCyanSurface else RashGoldSurface
    val arrow = if (isLeftHandTraffic) {
        Icons.AutoMirrored.Rounded.ArrowBack
    } else {
        Icons.AutoMirrored.Rounded.ArrowForward
    }

    Surface(
        shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
        color = surface,
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 4.dp else 6.dp,
                vertical = if (compact) 1.dp else 3.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!compact) {
                Text(
                    text = "KEEP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = accent,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = arrow,
                contentDescription = if (isLeftHandTraffic) "Keep left" else "Keep right",
                tint = accent,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
        }
    }
}

@Composable
internal fun VisualMetaChip(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Surface(
        shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
        color = RashSurfaceElevated.copy(alpha = 0.90f),
        border = BorderStroke(0.8.dp, RashBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HeatFlameRow(
    tier: Int,
    iconSize: Int
) {
    val activeCount = tier.coerceIn(1, 5)
    val flameColor = difficultyColor(activeCount)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        for (i in 1..5) {
            Icon(
                imageVector = Icons.Rounded.Whatshot,
                contentDescription = null,
                tint = if (i <= activeCount) flameColor else Color(0x3394A3B8),
                modifier = Modifier.size(iconSize.dp)
            )
        }
    }
}

internal data class BadgeVisual(
    val icon: ImageVector,
    val label: String,
    val color: Color
)

internal fun weatherBadgeMeta(weather: RashWeather): BadgeVisual = when (weather) {
    RashWeather.CLEAR -> BadgeVisual(Icons.Rounded.WbSunny, "DRY", RashGold)
    RashWeather.DUST -> BadgeVisual(Icons.Rounded.Grain, "DUST", RashAmber)
    RashWeather.SNOW -> BadgeVisual(Icons.Rounded.AcUnit, "SNOW", RashCyanSoft)
    RashWeather.RAIN -> BadgeVisual(Icons.Rounded.WaterDrop, "RAIN", RashCyan)
}

internal fun surfaceBadgeMeta(surfaceLabel: String): BadgeVisual {
    val s = surfaceLabel.uppercase(Locale.US)
    return when {
        s.contains("ICE") || s.contains("SNOW") || s.contains("FROST") || s.contains("GLACIER") ->
            BadgeVisual(Icons.Rounded.AcUnit, "ICE", RashCyanSoft)
        s.contains("MUD") || s.contains("SWAMP") || s.contains("MONSOON") || s.contains("WET") || s.contains("DAMP") || s.contains("MIST") ->
            BadgeVisual(Icons.Rounded.WaterDrop, if (s.contains("MUD")) "MUD" else "WET", RashCyan)
        s.contains("SAND") || s.contains("SALT") || s.contains("DESERT") || s.contains("SAVANNA") ->
            BadgeVisual(Icons.Rounded.Grain, "SAND", RashGold)
        s.contains("DIRT") || s.contains("GRAVEL") || s.contains("ROCK") || s.contains("COBBLE") || s.contains("POTHOLE") ->
            BadgeVisual(Icons.Rounded.Terrain, "DIRT", RashAmber)
        else ->
            BadgeVisual(Icons.Rounded.Speed, "ROAD", RashGreen)
    }
}

internal fun difficultyColor(tier: Int): Color = when (tier) {
    1 -> RashGreen
    2 -> RashCyanSoft
    3 -> RashGold
    4 -> RashAmber
    else -> RashCrimsonSoft
}

internal fun placeLabel(place: Int): String = when (place) {
    1 -> "1ST"
    2 -> "2ND"
    3 -> "3RD"
    else -> "${place}TH"
}

@Composable
internal fun TrackRouteGraph(
    forks: List<RouteForkZone>,
    trackLengthMeters: Float,
    trackAccent: Color,
    routeCombos: Int,
    compact: Boolean
) {
    val branchPath = remember { Path() }
    Surface(
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = Color(0xCC090A0C),
        border = BorderStroke(0.8.dp, RashBorder),
        modifier = Modifier.fillMaxWidth().testTag("track_route_graph")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.AltRoute,
                        contentDescription = null,
                        tint = trackAccent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${forks.size} FORKS",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 9.5.sp
                        ),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$routeCombos ROUTES",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 9.5.sp
                    ),
                    color = trackAccent,
                    maxLines = 1
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 20.dp else 24.dp)
            ) {
                val padX = 7.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val cy = size.height * 0.5f
                val spreadY = size.height * 0.38f
                val totalM = trackLengthMeters.coerceAtLeast(1f)

                drawLine(
                    color = Color(0x4594A3B8),
                    start = Offset(padX, cy),
                    end = Offset(size.width - padX, cy),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )

                for (i in 0 until forks.size) {
                    val fork = forks[i]
                    val sx = padX + (fork.startZ / totalM).coerceIn(0.02f, 0.94f) * usableW
                    val cx = padX + (fork.commitZ / totalM).coerceIn(0.03f, 0.95f) * usableW
                    val ex = padX + (fork.endZ / totalM).coerceIn(0.06f, 0.98f) * usableW
                    val midX = (cx + ex) * 0.5f

                    val leftIsShortcut = fork.left.lengthFactor < 0.96f
                    val rightIsShortcut = fork.right.lengthFactor < 0.96f

                    branchPath.reset()
                    branchPath.moveTo(sx, cy)
                    branchPath.cubicTo(
                        cx, cy - spreadY * 0.8f,
                        midX - (ex - cx) * 0.22f, cy - spreadY,
                        midX, cy - spreadY
                    )
                    branchPath.cubicTo(
                        midX + (ex - cx) * 0.22f, cy - spreadY,
                        ex - (ex - cx) * 0.08f, cy - spreadY * 0.65f,
                        ex, cy
                    )
                    drawPath(
                        path = branchPath,
                        color = fork.left.archetype.accent.copy(alpha = if (leftIsShortcut) 0.95f else 0.72f),
                        style = Stroke(width = (if (leftIsShortcut) 2.0f else 1.4f).dp.toPx(), cap = StrokeCap.Round)
                    )

                    branchPath.reset()
                    branchPath.moveTo(sx, cy)
                    branchPath.cubicTo(
                        cx, cy + spreadY * 0.8f,
                        midX - (ex - cx) * 0.22f, cy + spreadY,
                        midX, cy + spreadY
                    )
                    branchPath.cubicTo(
                        midX + (ex - cx) * 0.22f, cy + spreadY,
                        ex - (ex - cx) * 0.08f, cy + spreadY * 0.65f,
                        ex, cy
                    )
                    drawPath(
                        path = branchPath,
                        color = fork.right.archetype.accent.copy(alpha = if (rightIsShortcut) 0.95f else 0.72f),
                        style = Stroke(width = (if (rightIsShortcut) 2.0f else 1.4f).dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = Offset(sx, cy))
                    drawCircle(color = trackAccent, radius = 1.9.dp.toPx(), center = Offset(ex, cy))
                }

                drawCircle(color = RashGreen, radius = 3.2.dp.toPx(), center = Offset(padX, cy))
                drawCircle(color = RashGold, radius = 3.8.dp.toPx(), center = Offset(size.width - padX, cy))
                drawCircle(color = RashNitroInk, radius = 1.6.dp.toPx(), center = Offset(size.width - padX, cy))
            }
        }
    }
}
