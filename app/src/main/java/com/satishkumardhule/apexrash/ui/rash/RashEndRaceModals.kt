package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RaceStatsBreakdown
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

// Unified motorsport modal palette (consolidated with Color.kt theme tokens)
private val EndSurfaceDeep = com.satishkumardhule.apexrash.ui.theme.RashSurface
private val EndTileBg = com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
private val EndBorder = com.satishkumardhule.apexrash.ui.theme.RashBorder
private val EndGold = com.satishkumardhule.apexrash.ui.theme.RashGold
private val EndEmber = com.satishkumardhule.apexrash.ui.theme.RashMagenta
private val EndCyan = com.satishkumardhule.apexrash.ui.theme.RashCyan
private val EndCrimson = com.satishkumardhule.apexrash.ui.theme.RashCrimson
private val EndEmerald = com.satishkumardhule.apexrash.ui.theme.RashGreen
private val EndMuted = com.satishkumardhule.apexrash.ui.theme.TextMuted

private val BustedFrameBrush = Brush.horizontalGradient(
    listOf(EndCrimson, EndCyan, EndCrimson)
)
private val BustedScrimBrush = Brush.verticalGradient(
    0f to Color(0x14000000),
    0.52f to RashVoid.copy(alpha = 0.28f),
    1f to RashVoid.copy(alpha = 0.94f)
)
private val VictoryGlowBrush = Brush.radialGradient(
    listOf(EndGold.copy(alpha = 0.30f), EndGold.copy(alpha = 0f))
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RashRaceFinishModal(
    state: RashUiState,
    overlay: RashOverlay.RaceFinish,
    onNextTrack: (Int) -> Unit,
    onRetry: () -> Unit,
    onContinueEndless: () -> Unit = {},
    onOpenGarage: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val track = remember(overlay.trackIndex) {
        RashCatalog.tracks.getOrElse(overlay.trackIndex) { RashCatalog.tracks.first() }
    }
    val stats = overlay.stats
    val suffix = when (overlay.place) {
        1 -> "ST"
        2 -> "ND"
        3 -> "RD"
        else -> "TH"
    }
    val isPodium = overlay.place <= 3
    val heroAccent = if (isPodium) EndGold else EndEmerald
    val nextIdx = (overlay.trackIndex + 1).coerceAtMost(RashCatalog.tracks.lastIndex)

    val operator = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val bike = remember(state.playerBikeId) { RashCatalog.bikeById(state.playerBikeId) }
    val distKmLabel = remember(overlay.totalDistanceM) {
        String.format(Locale.US, "%.1f KM", overlay.totalDistanceM.coerceAtLeast(0f) / 1000f)
    }
    val bestLapLabel = remember(overlay.bestLapSec) {
        if (overlay.bestLapSec > 0.1f) String.format(Locale.US, "%.1fs", overlay.bestLapSec) else "--"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val modalMaxH = maxHeight
        val isLandscapeModal = maxWidth >= 540.dp && modalMaxH < 520.dp
        val isShort = modalMaxH < 680.dp
        val isNarrow = maxWidth < 340.dp
        var showFullStats by remember { mutableStateOf(false) }

        if (isLandscapeModal) {
            val heroHeight = (modalMaxH - 28.dp).coerceIn(196.dp, 268.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = modalMaxH.coerceAtMost(420.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Pane: Full-height photorealistic finish showcase
                Box(
                    modifier = Modifier
                        .weight(0.92f)
                        .height(heroHeight)
                        .clip(CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
                        .border(1.5.dp, heroAccent.copy(alpha = 0.85f), CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_end_victory),
                        contentDescription = "Crimson sports sedan at dusk highway circuit finish line",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("victory_3d_scene")
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(BustedScrimBrush)
                    )
                    VictoryPhotoFxOverlay(
                        accent = heroAccent,
                        calmMode = state.calmMode,
                        modifier = Modifier.matchParentSize()
                    )
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashVoid.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = heroAccent, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${overlay.place}$suffix PLACE • ${overlay.lapsCompleted} LAPS",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = heroAccent,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashGreenSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, EndEmerald.copy(alpha = 0.80f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "+$${fmt.format(overlay.totalCashEarned)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.sp
                            ),
                            color = EndEmerald,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ModalBadgeChip("HEAT ${overlay.heatReached}", if (overlay.heatReached >= 2) EndCrimson else EndGold, RashVoid.copy(alpha = 0.88f))
                            if (overlay.newBestTime) {
                                ModalBadgeChip("NEW PB", EndEmerald, RashGreenSurface.copy(alpha = 0.92f))
                            }
                            if (overlay.bossDefeated) {
                                ModalBadgeChip("BOSS KO", EndGold, RashGoldSurface.copy(alpha = 0.92f))
                            }
                        }
                        Surface(
                            shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                            color = RashVoid.copy(alpha = 0.88f),
                            border = BorderStroke(0.9.dp, EndBorder)
                        ) {
                            Text(
                                text = "${operator.callsign} • ${bike.name} • $distKmLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Right Pane: Telemetry, Payouts & Actions
                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .heightIn(max = modalMaxH - 28.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CIRCUIT COMPLETE",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 20.sp,
                                    letterSpacing = 1.sp
                                ),
                                color = heroAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${overlay.trackName} • ${String.format(Locale.US, "%.1fs", overlay.raceTimeSec)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                        color = EndSurfaceDeep,
                        border = BorderStroke(1.dp, EndBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PayoutIconPill(Icons.Rounded.EmojiEvents, "PRIZE", "$${fmt.format(overlay.prizeCash)}", EndGold)
                            PayoutIconPill(Icons.Rounded.SportsMartialArts, "KO", "$${fmt.format(overlay.combatCash)}", EndEmber)
                            if (state.winStreak >= 1) {
                                PayoutIconPill(Icons.Rounded.LocalFireDepartment, "STREAK", "${state.winStreak}×", Color(0xFFFF8A5B))
                            }
                        }
                    }

                    EndRaceCompactKpiBar(
                        kpi1Label = "TOP",
                        kpi1Value = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
                        kpi1Accent = EndCyan,
                        kpi2Label = "BEST LAP",
                        kpi2Value = bestLapLabel,
                        kpi2Accent = EndGold,
                        kpi3Label = "KO",
                        kpi3Value = "${stats.takedowns}",
                        kpi3Accent = EndEmerald,
                        expanded = showFullStats,
                        onToggleExpanded = { showFullStats = !showFullStats }
                    )
                    if (showFullStats) {
                        RaceStatsBreakdownGrid(
                            stats = stats,
                            speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
                            progressPct = 100
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (overlay.isEndlessEligible) {
                            OutlinedButton(
                                onClick = onContinueEndless,
                                modifier = Modifier
                                    .weight(1.05f)
                                    .height(48.dp)
                                    .testTag("rash_endless_button"),
                                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = RashCyanSurface,
                                    contentColor = EndCyan
                                ),
                                border = BorderStroke(1.3.dp, EndCyan),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Rounded.AllInclusive, contentDescription = null, tint = EndCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ENDLESS",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("rash_retry_button"),
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = EndTileBg,
                                contentColor = EndGold
                            ),
                            border = BorderStroke(1.dp, EndGold.copy(alpha = 0.68f)),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EndGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AGAIN",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (overlay.hasNextTrack) {
                            RashPrimaryCta(
                                text = "NEXT",
                                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                onClick = { onNextTrack(nextIdx) },
                                height = 48.dp,
                                fontSizeSp = 13f,
                                modifier = Modifier
                                    .weight(0.95f)
                                    .testTag("rash_next_track_button")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ModalSecondaryButton(
                            label = "PROFILE",
                            icon = Icons.Rounded.Badge,
                            onClick = onOpenProfile,
                            textColor = EndCyan,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("finish_profile_button")
                        )
                        ModalSecondaryButton("GARAGE", Icons.Rounded.Build, onOpenGarage, EndGold, Modifier.weight(1f))
                        ModalSecondaryButton("TRACKS", Icons.Rounded.Map, onOpenTracks, TextPrimary, Modifier.weight(1f))
                    }
                }
            }
        } else {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight.coerceAtMost(640.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isNarrow) 10.dp else 14.dp, vertical = if (isShort) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
    ) {
        // Photorealistic Victory Finish Line Showcase
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isShort) 114.dp else 142.dp)
                .clip(CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
                .border(1.5.dp, heroAccent.copy(alpha = 0.85f), CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_end_victory),
                contentDescription = "Crimson sports sedan at dusk highway circuit finish line",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .testTag("victory_3d_scene")
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(BustedScrimBrush)
            )
            VictoryPhotoFxOverlay(
                accent = heroAccent,
                calmMode = state.calmMode,
                modifier = Modifier.matchParentSize()
            )
            if (isShort) {
                // Radical compact layout: overlay place + payout directly on photo banner
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = RashVoid.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = heroAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "CIRCUIT COMPLETE • ${overlay.lapsCompleted} LAPS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                letterSpacing = 0.9.sp
                            ),
                            color = heroAccent,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = RashGreenSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, EndEmerald.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "+$${fmt.format(overlay.totalCashEarned)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 14.sp
                        ),
                        color = EndEmerald,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = RashVoid.copy(alpha = 0.88f),
                        border = BorderStroke(0.9.dp, EndBorder)
                    ) {
                        Text(
                            text = "${overlay.trackName} • ${overlay.place}$suffix • $distKmLabel",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    ModalBadgeChip("HEAT ${overlay.heatReached}", if (overlay.heatReached >= 2) EndCrimson else EndGold, RashVoid.copy(alpha = 0.88f))
                    if (overlay.newBestTime) {
                        ModalBadgeChip("PB", EndEmerald, RashGreenSurface.copy(alpha = 0.90f))
                    }
                }
            } else {
                Surface(
                    shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                    color = RashVoid.copy(alpha = 0.86f),
                    border = BorderStroke(0.9.dp, EndBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${operator.callsign} • ${bike.name}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp, letterSpacing = 0.6.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (!isShort) {
            // Horizontal Podium Hero saves ~60dp vertically so modal stays compact
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(VictoryGlowBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(RashGoldSurface)
                            .border(1.5.dp, heroAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = heroAccent,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${overlay.place}$suffix PLACE!",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 23.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = heroAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${overlay.trackName} • ${String.format(Locale.US, "%.1fs", overlay.raceTimeSec)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Instant Total Payout Badge
                Surface(
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    color = RashGreenSurface,
                    border = BorderStroke(1.dp, EndEmerald.copy(alpha = 0.72f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "PAYOUT",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.8.sp),
                            color = EndEmerald.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                        Text(
                            text = "+$${fmt.format(overlay.totalCashEarned)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp
                            ),
                            color = EndEmerald,
                            maxLines = 1
                        )
                    }
                }
            }

            // Compact Icon + Cash Pill Breakdown (PRIZE / KO / STREAK / BOSS + status chips)
            Surface(
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                color = EndSurfaceDeep,
                border = BorderStroke(1.dp, EndBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    PayoutIconPill(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "PRIZE",
                        value = "$${fmt.format(overlay.prizeCash)}",
                        accent = EndGold
                    )
                    PayoutIconPill(
                        icon = Icons.Rounded.SportsMartialArts,
                        label = "KO",
                        value = "$${fmt.format(overlay.combatCash)}",
                        accent = EndEmber
                    )
                    if (state.winStreak >= 1) {
                        PayoutIconPill(
                            icon = Icons.Rounded.LocalFireDepartment,
                            label = "STREAK",
                            value = "${state.winStreak}×",
                            accent = Color(0xFFFF8A5B)
                        )
                    }
                    if (overlay.bossDefeated) {
                        PayoutIconPill(
                            icon = Icons.Rounded.Star,
                            label = "BOSS",
                            value = "KO!",
                            accent = EndGold
                        )
                    }
                    if (overlay.newBestTime) {
                        ModalBadgeChip("NEW PB", EndEmerald, RashGreenSurface)
                    }
                }
            }
        }

        // Crisp 3-KPI strip with expandable MORE toggle for full breakdown
        EndRaceCompactKpiBar(
            kpi1Label = "TOP",
            kpi1Value = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
            kpi1Accent = EndCyan,
            kpi2Label = "BEST LAP",
            kpi2Value = bestLapLabel,
            kpi2Accent = EndGold,
            kpi3Label = "KO",
            kpi3Value = "${stats.takedowns}",
            kpi3Accent = EndEmerald,
            expanded = showFullStats,
            onToggleExpanded = { showFullStats = !showFullStats }
        )
        if (showFullStats) {
            RaceStatsBreakdownGrid(
                stats = stats,
                speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
                progressPct = 100
            )
        }

        // Primary action row: ENDLESS MODE + PLAY AGAIN + optional NEXT
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (overlay.isEndlessEligible) {
                OutlinedButton(
                    onClick = onContinueEndless,
                    modifier = Modifier
                        .weight(1.05f)
                        .height(50.dp)
                        .testTag("rash_endless_button"),
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = RashCyanSurface,
                        contentColor = EndCyan
                    ),
                    border = BorderStroke(1.3.dp, EndCyan),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Rounded.AllInclusive, contentDescription = null, tint = EndCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ENDLESS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("rash_retry_button"),
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = EndTileBg,
                    contentColor = EndGold
                ),
                border = BorderStroke(1.dp, EndGold.copy(alpha = 0.68f)),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EndGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "PLAY AGAIN",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (overlay.hasNextTrack) {
                RashPrimaryCta(
                    text = "NEXT",
                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = { onNextTrack(nextIdx) },
                    height = 50.dp,
                    fontSizeSp = 13f,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("rash_next_track_button")
                )
            }
        }

        // Secondary compact icon navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ModalSecondaryButton(
                label = "PROFILE",
                icon = Icons.Rounded.Badge,
                onClick = onOpenProfile,
                textColor = EndCyan,
                modifier = Modifier
                    .weight(1f)
                    .testTag("finish_profile_button")
            )
            ModalSecondaryButton(
                label = "GARAGE",
                icon = Icons.Rounded.Build,
                onClick = onOpenGarage,
                textColor = EndGold,
                modifier = Modifier.weight(1f)
            )
            ModalSecondaryButton(
                label = "TRACKS",
                icon = Icons.Rounded.Map,
                onClick = onOpenTracks,
                textColor = TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
    }
    }
}

@Composable
fun RashRaceFailModal(
    state: RashUiState,
    overlay: RashOverlay.RaceFail,
    onRetry: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit,
    onGoHome: () -> Unit
) {
    val isBusted = overlay.reason == "BUSTED"
    val stats = overlay.stats
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }

    val operator = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val frameAccent = if (isBusted) EndCrimson else EndEmber
    val frameShape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp)
    val failDistKm = remember(overlay.totalDistanceM) {
        String.format(Locale.US, "%.1f KM", overlay.totalDistanceM.coerceAtLeast(0f) / 1000f)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val modalMaxH = maxHeight
        val isLandscapeModal = maxWidth >= 540.dp && modalMaxH < 520.dp
        val isShort = modalMaxH < 680.dp
        val isNarrow = maxWidth < 340.dp
        var showFullStats by remember { mutableStateOf(false) }

        if (isLandscapeModal) {
            val heroHeight = (modalMaxH - 28.dp).coerceIn(196.dp, 268.dp)
            val topDisplaySpd = maxOf(stats.topSpeedMph, overlay.bestSpeedMph)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = modalMaxH.coerceAtMost(420.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Pane: Full-height aftermath scene
                Box(
                    modifier = Modifier
                        .weight(0.92f)
                        .height(heroHeight)
                        .clip(frameShape)
                        .border(width = 1.6.dp, brush = if (isBusted) BustedFrameBrush else Brush.horizontalGradient(listOf(EndEmber, EndCrimson, EndGold)), shape = frameShape)
                        .testTag(if (isBusted) "busted_illustration" else "wrecked_3d_scene")
                ) {
                    Image(
                        painter = painterResource(
                            id = if (isBusted) R.drawable.img_end_busted else R.drawable.img_end_wrecked
                        ),
                        contentDescription = if (isBusted) {
                            "Crimson sports sedan boxed in by police interceptors on wet highway"
                        } else {
                            "Wrecked crimson sports sedan against highway guardrail at night"
                        },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(BustedScrimBrush)
                    )
                    if (isBusted) {
                        BustedPhotoFxOverlay(calmMode = state.calmMode, modifier = Modifier.matchParentSize())
                        BustedRecBadge(calmMode = state.calmMode, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
                    } else {
                        WreckedPhotoFxOverlay(calmMode = state.calmMode, modifier = Modifier.matchParentSize())
                        WreckedHazardBadge(calmMode = state.calmMode, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = if (isBusted) Color(0xE8B91C1C) else Color(0xE8C2410C),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .rotate(-3f)
                    ) {
                        Text(
                            text = if (isBusted) "BUSTED!" else "WRECKED!",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = RashVoid.copy(alpha = 0.88f),
                        border = BorderStroke(0.9.dp, EndBorder),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${operator.callsign} • ${overlay.trackName} • LAP ${overlay.lapsCompleted}/${overlay.totalLaps}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Right Pane: Status chips, KPI strip, Rematch & secondary nav
                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .heightIn(max = modalMaxH - 28.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column {
                        Text(
                            text = if (isBusted) "PURSUIT TERMINATED" else "VEHICLE TOTALED",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 20.sp,
                                letterSpacing = 1.sp
                            ),
                            color = frameAccent,
                            maxLines = 1
                        )
                        Text(
                            text = if (isBusted) "Boxed in by highway interceptors" else "Structural integrity dropped to 0%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModalBadgeChip("HEAT ${overlay.heatReached}", EndCrimson, RashVoid.copy(alpha = 0.88f))
                        ModalBadgeChip("${overlay.takedowns} KO", EndGold, RashGoldSurface.copy(alpha = 0.90f))
                        ModalBadgeChip("SALVAGE +$${overlay.cashKept}", EndEmerald, RashGreenSurface.copy(alpha = 0.90f))
                    }

                    EndRaceCompactKpiBar(
                        kpi1Label = "TOP",
                        kpi1Value = "${track.displaySpeed(topDisplaySpd.toFloat())} ${track.speedUnitLabel}",
                        kpi1Accent = EndCyan,
                        kpi2Label = "DIST",
                        kpi2Value = failDistKm,
                        kpi2Accent = EndGold,
                        kpi3Label = "HEAT",
                        kpi3Value = "LV ${overlay.heatReached}",
                        kpi3Accent = if (isBusted || overlay.heatReached >= 2) EndCrimson else EndEmerald,
                        expanded = showFullStats,
                        onToggleExpanded = { showFullStats = !showFullStats }
                    )
                    if (showFullStats) {
                        RaceStatsBreakdownGrid(
                            stats = stats,
                            speedDisplay = "${track.displaySpeed(topDisplaySpd.toFloat())} ${track.speedUnitLabel}",
                            progressPct = overlay.progressPct
                        )
                    }

                    RashPrimaryCta(
                        text = "REMATCH",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRetry,
                        height = 48.dp,
                        fontSizeSp = 14f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rash_fail_retry")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ModalSecondaryButton("GARAGE", Icons.Rounded.Build, onOpenGarage, EndGold, Modifier.weight(1f))
                        ModalSecondaryButton(
                            label = "PROFILE",
                            icon = Icons.Rounded.Badge,
                            onClick = onOpenProfile,
                            textColor = EndCyan,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("busted_profile_button")
                        )
                        ModalSecondaryButton("MENU", Icons.Rounded.Home, onGoHome, TextSecondary, Modifier.weight(1f))
                    }
                }
            }
        } else {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight.coerceAtMost(640.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isNarrow) 10.dp else 14.dp, vertical = if (isShort) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
    ) {
        // Photorealistic Nighttime Arrest / Crash Aftermath Scene
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isShort) 118.dp else 178.dp)
                .clip(frameShape)
                .border(width = 1.6.dp, brush = if (isBusted) BustedFrameBrush else Brush.horizontalGradient(listOf(EndEmber, EndCrimson, EndGold)), shape = frameShape)
                .testTag(if (isBusted) "busted_illustration" else "wrecked_3d_scene")
        ) {
            Image(
                painter = painterResource(
                    id = if (isBusted) R.drawable.img_end_busted else R.drawable.img_end_wrecked
                ),
                contentDescription = if (isBusted) {
                    "Crimson sports sedan boxed in by police interceptors on wet highway"
                } else {
                    "Wrecked crimson sports sedan against highway guardrail at night"
                },
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(BustedScrimBrush)
            )
            if (isBusted) {
                BustedPhotoFxOverlay(
                    calmMode = state.calmMode,
                    modifier = Modifier.matchParentSize()
                )
                BustedRecBadge(
                    calmMode = state.calmMode,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            } else {
                WreckedPhotoFxOverlay(
                    calmMode = state.calmMode,
                    modifier = Modifier.matchParentSize()
                )
                WreckedHazardBadge(
                    calmMode = state.calmMode,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }
            Surface(
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                color = if (isBusted) Color(0xE8B91C1C) else Color(0xE8C2410C),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .rotate(-3f)
            ) {
                Text(
                    text = if (isBusted) "BUSTED!" else "WRECKED!",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = DisplayFontFamily,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }
            if (isShort) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModalBadgeChip("LAP ${overlay.lapsCompleted}/${overlay.totalLaps}", EndCyan, RashCyanSurface.copy(alpha = 0.90f))
                        ModalBadgeChip("${overlay.takedowns} KO", EndGold, RashGoldSurface.copy(alpha = 0.90f))
                        ModalBadgeChip("+$${overlay.cashKept}", EndEmerald, RashGreenSurface.copy(alpha = 0.90f))
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = RashVoid.copy(alpha = 0.88f),
                        border = BorderStroke(0.9.dp, EndBorder)
                    ) {
                        Text(
                            text = failDistKm,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 10.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                    color = RashVoid.copy(alpha = 0.86f),
                    border = BorderStroke(0.9.dp, EndBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${operator.callsign} • ${overlay.trackName} • LAP ${overlay.lapsCompleted}/${overlay.totalLaps}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (!isShort) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                ModalBadgeChip("HEAT ${overlay.heatReached}", EndCrimson, RashVoid.copy(alpha = 0.88f))
                ModalBadgeChip("${overlay.takedowns} KO", EndGold, RashGoldSurface.copy(alpha = 0.90f))
                ModalBadgeChip("SALVAGE +$${overlay.cashKept}", EndEmerald, RashGreenSurface.copy(alpha = 0.90f))
            }
        }

        // Crisp 3-KPI strip with expandable MORE toggle for full breakdown
        val topDisplaySpd = maxOf(stats.topSpeedMph, overlay.bestSpeedMph)
        EndRaceCompactKpiBar(
            kpi1Label = "TOP",
            kpi1Value = "${track.displaySpeed(topDisplaySpd.toFloat())} ${track.speedUnitLabel}",
            kpi1Accent = EndCyan,
            kpi2Label = "DIST",
            kpi2Value = failDistKm,
            kpi2Accent = EndGold,
            kpi3Label = "HEAT",
            kpi3Value = "LV ${overlay.heatReached}",
            kpi3Accent = if (isBusted || overlay.heatReached >= 2) EndCrimson else EndEmerald,
            expanded = showFullStats,
            onToggleExpanded = { showFullStats = !showFullStats }
        )
        if (showFullStats) {
            RaceStatsBreakdownGrid(
                stats = stats,
                speedDisplay = "${track.displaySpeed(topDisplaySpd.toFloat())} ${track.speedUnitLabel}",
                progressPct = overlay.progressPct
            )
        }

        // Instant REMATCH primary CTA
        RashPrimaryCta(
            text = "REMATCH",
            leadingIcon = Icons.Rounded.Refresh,
            onClick = onRetry,
            height = 50.dp,
            fontSizeSp = 14f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rash_fail_retry")
        )

        // Secondary compact actions: GARAGE, PROFILE, MENU
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ModalSecondaryButton(
                label = "GARAGE",
                icon = Icons.Rounded.Build,
                onClick = onOpenGarage,
                textColor = EndGold,
                modifier = Modifier.weight(1f)
            )
            ModalSecondaryButton(
                label = "PROFILE",
                icon = Icons.Rounded.Badge,
                onClick = onOpenProfile,
                textColor = EndCyan,
                modifier = Modifier
                    .weight(1f)
                    .testTag("busted_profile_button")
            )
            ModalSecondaryButton(
                label = "MENU",
                icon = Icons.Rounded.Home,
                onClick = onGoHome,
                textColor = TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
    }
    }
}

@Composable
private fun PayoutIconPill(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.52f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.5.sp),
                color = TextSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EndRaceCompactKpiBar(
    kpi1Label: String,
    kpi1Value: String,
    kpi1Accent: Color,
    kpi2Label: String,
    kpi2Value: String,
    kpi2Accent: Color,
    kpi3Label: String,
    kpi3Value: String,
    kpi3Accent: Color,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = EndSurfaceDeep,
        border = BorderStroke(0.9.dp, EndBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EndStatTile(kpi1Label, kpi1Value, kpi1Accent, Modifier.weight(1.2f))
            EndStatTile(kpi2Label, kpi2Value, kpi2Accent, Modifier.weight(0.8f))
            EndStatTile(kpi3Label, kpi3Value, kpi3Accent, Modifier.weight(0.9f))
            Surface(
                onClick = onToggleExpanded,
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                color = if (expanded) EndCyan.copy(alpha = 0.18f) else EndTileBg,
                border = BorderStroke(0.9.dp, if (expanded) EndCyan else EndBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("end_race_stats_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (expanded) "LESS" else "MORE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = if (expanded) EndCyan else TextSecondary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Hide full stats" else "Show full stats",
                        tint = if (expanded) EndCyan else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RaceStatsBreakdownGrid(
    stats: RaceStatsBreakdown,
    speedDisplay: String,
    progressPct: Int
) {
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = EndSurfaceDeep,
        border = BorderStroke(0.9.dp, EndBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("end_race_stats_grid")
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                EndStatTile("TOP SPD", speedDisplay, EndCyan, Modifier.weight(1f))
                EndStatTile("HITS/KO", "${stats.hitsLanded}/${stats.takedowns}", EndGold, Modifier.weight(1f))
                EndStatTile("NEAR", "${stats.nearMisses}", EndEmerald, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                EndStatTile("SHORT", "${stats.shortcutsTaken}", Color(0xFFFF8A5B), Modifier.weight(1f))
                EndStatTile("COPS", "${stats.speedTrapsHit}/${stats.copsHit}", EndEmber, Modifier.weight(1f))
                EndStatTile(
                    if (progressPct < 100) "DONE" else "TIME",
                    if (progressPct < 100) "${progressPct}%" else String.format(Locale.US, "%.1fs", stats.durationSec),
                    EndCyan,
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EndStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
        color = EndTileBg,
        border = BorderStroke(0.7.dp, EndBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.4.sp),
                color = EndMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModalBadgeChip(text: String, accent: Color, bg: Color) {
    Surface(
        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
        color = bg,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.72f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 8.5.sp,
                letterSpacing = 0.7.sp
            ),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ModalSecondaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = EndTileBg,
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, EndBorder),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                letterSpacing = 0.2.sp,
                fontSize = 9.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
