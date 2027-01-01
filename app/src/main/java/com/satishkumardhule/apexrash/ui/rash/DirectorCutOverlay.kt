package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.satishkumardhule.apexrash.rash.ReplayClipExportData
import com.satishkumardhule.apexrash.rash.ViralReplayExporter
import kotlinx.coroutines.launch
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.BuildConfig
import com.satishkumardhule.apexrash.rash.DirectorCutHudSnapshot
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

private val DockSurface = Color(0xC8070B12)
private val DockBorder = Color.White.copy(alpha = 0.24f)

/**
 * Full-bleed transparent Director's Cut end-of-race overlay.
 * Keeps the central ~70% of the viewport 100% unobstructed so the player watches
 * the live slow-motion multi-angle 3D replay of the final seconds.
 * Compact cinema bars float cleanly at the top and bottom safe edges.
 */
@Composable
fun DirectorCutEndOverlay(
    state: RashUiState,
    overlay: RashOverlay,
    replaySnapshotProvider: () -> DirectorCutHudSnapshot,
    onRestartReplay: () -> Unit,
    onToggleReplayPause: () -> Unit,
    onCycleReplayAngle: () -> Unit,
    onNextTrack: (Int) -> Unit,
    onRetry: () -> Unit,
    onContinueEndless: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenProfile: () -> Unit,
    onGoHome: () -> Unit,
    onRequestDoubleReward: () -> Unit,
    exportClipProvider: () -> ReplayClipExportData = { ReplayClipExportData(emptyList(), null, "HIGHWAY CIRCUIT", 0f) },
    onReplayShared: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    var replayHud by remember { mutableStateOf(replaySnapshotProvider()) }
    var showStatsDrawer by remember { mutableStateOf(false) }
    var isExportingClip by remember { mutableStateOf(false) }

    // Poll lightweight replay telemetry at ~16 Hz for crisp progress bar & angle label
    LaunchedEffect(overlay) {
        showStatsDrawer = false
        while (true) {
            replayHud = replaySnapshotProvider()
            delay(60L)
        }
    }

    val isFinish = overlay is RashOverlay.RaceFinish
    val isBusted = overlay is RashOverlay.RaceFail && overlay.reason == "BUSTED"
    val finishOv = overlay as? RashOverlay.RaceFinish
    val failOv = overlay as? RashOverlay.RaceFail

    val accent = when {
        finishOv != null -> if (finishOv.place <= 3) RashGold else RashGreen
        isBusted -> RashCrimson
        else -> RashMagenta
    }
    val track = remember(state.selectedTrackIndex, finishOv?.trackIndex) {
        val idx = finishOv?.trackIndex ?: state.selectedTrackIndex
        RashCatalog.tracks.getOrElse(idx) { RashCatalog.tracks.first() }
    }

    val badgeText: String
    val headline: String
    val inlineSummary: String
    val badgeIcon: ImageVector
    val heroTestTag: String

    if (finishOv != null) {
        val suffix = when (finishOv.place) {
            1 -> "ST"
            2 -> "ND"
            3 -> "RD"
            else -> "TH"
        }
        badgeText = "${finishOv.place}$suffix"
        headline = if (finishOv.place == 1) "VICTORY" else "FINISHED"
        badgeIcon = Icons.Rounded.EmojiEvents
        heroTestTag = "victory_3d_scene"
        val spd = "${track.displaySpeed(finishOv.stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}"
        val dist = String.format(Locale.US, "%.1f KM", finishOv.totalDistanceM.coerceAtLeast(0f) / 1000f)
        inlineSummary = "${finishOv.trackName} • +$${fmt.format(finishOv.totalCashEarned)} • $spd • $dist • ${String.format(Locale.US, "%.1fs", finishOv.raceTimeSec)}"
    } else {
        val f = failOv!!
        badgeText = if (isBusted) "BUSTED" else "WRECKED"
        headline = if (isBusted) "PURSUIT ENDED" else "TOTALED"
        badgeIcon = if (isBusted) Icons.Rounded.Gavel else Icons.Rounded.Warning
        heroTestTag = if (isBusted) "busted_illustration" else "wrecked_3d_scene"
        val topSpd = maxOf(f.stats.topSpeedMph, f.bestSpeedMph)
        val spd = "${track.displaySpeed(topSpd.toFloat())} ${track.speedUnitLabel}"
        val dist = String.format(Locale.US, "%.1f KM", f.totalDistanceM.coerceAtLeast(0f) / 1000f)
        inlineSummary = "${f.trackName} • LAP ${f.lapsCompleted}/${f.totalLaps} • ${f.progressPct}% • $spd • $dist • +$${fmt.format(f.cashKept)}"
    }

    val pulseInf = rememberInfiniteTransition(label = "recPulse")
    val recAlpha by pulseInf.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "recDotAlpha"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle cinema edge fades — center ~70% remains COMPLETELY transparent & clear!
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(82.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xD805070B),
                        0.68f to Color(0x8805070B),
                        1f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.38f to Color(0x8805070B),
                        1f to Color(0xE005070B)
                    )
                )
        )

        // Tap open 3D space to dismiss stats popover if open
        if (showStatsDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { showStatsDrawer = false }
            )
        }

        // ── TOP FLOATING LETTERBOX BAR (Outcome + Inline KPI + Director's Cut Controls) ──
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag(heroTestTag),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Compact outcome badge + concise 1-line summary
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                        color = accent.copy(alpha = 0.24f),
                        border = BorderStroke(1.1.dp, accent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(badgeIcon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                ),
                                color = accent,
                                maxLines = 1
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = inlineSummary,
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right: Sleek Director's Cut replay controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Restart replay pill with blinking REC dot
                    Surface(
                        onClick = {
                            onRestartReplay()
                            replayHud = replaySnapshotProvider()
                        },
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = DockSurface,
                        border = BorderStroke(0.9.dp, DockBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("director_cut_replay_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(if (replayHud.paused) 0.35f else recAlpha)
                                    .background(RashCrimson, CircleShape)
                            )
                            Text(
                                text = "CUT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.7.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextPrimary,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Restart replay clip",
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    // Camera Angle Switcher pill
                    Surface(
                        onClick = {
                            onCycleReplayAngle()
                            replayHud = replaySnapshotProvider()
                        },
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = if (replayHud.manualAngle) RashCyan.copy(alpha = 0.22f) else DockSurface,
                        border = BorderStroke(0.9.dp, if (replayHud.manualAngle) RashCyan else DockBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("director_cut_cam_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Switch camera angle",
                                tint = RashCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = replayHud.angle.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = RashCyan,
                                maxLines = 1
                            )
                        }
                    }

                    // Pause / Play toggle
                    Surface(
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = DockSurface,
                        border = BorderStroke(0.9.dp, DockBorder)
                    ) {
                        IconButton(
                            onClick = {
                                onToggleReplayPause()
                                replayHud = replaySnapshotProvider()
                            },
                            modifier = Modifier.testTag("director_cut_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (replayHud.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (replayHud.paused) "Play replay" else "Pause replay",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Razor-thin replay timeline progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(replayHud.progress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(accent)
                )
            }
        }

        // ── OPTIONAL EXPANDABLE TRANSLUCENT STATS POPOVER (Closed by default!) ──
        AnimatedVisibility(
            visible = showStatsDrawer,
            enter = fadeIn(tween(160)) + slideInVertically { it / 3 },
            exit = fadeOut(tween(140)) + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = 12.dp, end = 12.dp, bottom = 68.dp)
        ) {
            Surface(
                shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                color = Color(0xDC0A101C),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .testTag("end_race_stats_grid")
            ) {
                if (finishOv != null) {
                    val s = finishOv.stats
                    val bestLapLabel = if (finishOv.bestLapSec > 0.1f) String.format(Locale.US, "%.1fs", finishOv.bestLapSec) else "--"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactStatPill("TOP SPD", "${track.displaySpeed(s.topSpeedMph.toFloat())} ${track.speedUnitLabel}", RashCyan, Modifier.weight(1f))
                        CompactStatPill("BEST LAP", bestLapLabel, RashGold, Modifier.weight(1f))
                        CompactStatPill("KO", "${s.hitsLanded}/${s.takedowns}", RashGreen, Modifier.weight(0.9f))
                        CompactStatPill("MISS", "${s.nearMisses}", RashCyan, Modifier.weight(0.85f))
                        CompactStatPill("HEAT", "LV ${finishOv.heatReached}", if (finishOv.heatReached >= 2) RashCrimson else RashGold, Modifier.weight(0.85f))
                        CompactStatPill("XP", "+${finishOv.passXpEarned}", RashCyan, Modifier.weight(0.85f))
                    }
                } else {
                    val f = failOv!!
                    val s = f.stats
                    val topSpd = maxOf(s.topSpeedMph, f.bestSpeedMph)
                    val dist = String.format(Locale.US, "%.1f KM", f.totalDistanceM.coerceAtLeast(0f) / 1000f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactStatPill("TOP SPD", "${track.displaySpeed(topSpd.toFloat())} ${track.speedUnitLabel}", RashCyan, Modifier.weight(1.05f))
                        CompactStatPill("DIST", dist, RashGold, Modifier.weight(0.95f))
                        CompactStatPill("PROG", "${f.progressPct}%", RashCyan, Modifier.weight(0.85f))
                        CompactStatPill("KO", "${s.hitsLanded}/${s.takedowns}", RashGreen, Modifier.weight(0.9f))
                        CompactStatPill("COPS", "${s.copsHit}", RashMagenta, Modifier.weight(0.8f))
                        CompactStatPill("XP", "+${f.passXpEarned}", RashCyan, Modifier.weight(0.85f))
                    }
                }
            }
        }

        // ── BOTTOM FLOATING COMPACT ACTION DOCK (Single sleek row!) ──
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Optional Stats drawer toggle
            DockGhostButton(
                label = "STATS",
                icon = Icons.Rounded.Equalizer,
                accent = if (showStatsDrawer) accent else TextSecondary,
                borderColor = if (showStatsDrawer) accent else DockBorder,
                onClick = { showStatsDrawer = !showStatsDrawer },
                tag = "director_cut_stats_btn"
            )

            // 1-Tap 9:16 Viral MP4 Share CTA (Shorts / Reels / WhatsApp Status)
            DockGhostButton(
                label = if (isExportingClip) "RENDERING…" else "SHARE CLIP",
                icon = Icons.Rounded.Share,
                accent = RashCyan,
                borderColor = RashCyan.copy(alpha = 0.85f),
                onClick = {
                    if (isExportingClip) return@DockGhostButton
                    isExportingClip = true
                    val clip = exportClipProvider()
                    scope.launch {
                        when (val res = ViralReplayExporter.exportVerticalMp4(context, clip)) {
                            is ViralReplayExporter.ExportResult.Success -> {
                                try {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        res.mp4File
                                    )
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_TEXT, "Check out my Road Slam Signal Trap clip! #RoadSlam")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Share Road Slam Replay")
                                    )
                                    onReplayShared()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Unable to open share sheet.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            is ViralReplayExporter.ExportResult.Unavailable -> {
                                Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            }
                            is ViralReplayExporter.ExportResult.Failed -> {
                                Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            }
                        }
                        isExportingClip = false
                    }
                },
                tag = "director_cut_share_clip_btn"
            )

            if (finishOv != null) {
                val nextIdx = (finishOv.trackIndex + 1).coerceAtMost(RashCatalog.tracks.lastIndex)
                if (BuildConfig.ENABLE_LIVE_MONETIZATION && finishOv.adDoubleAvailable && !finishOv.isCashDoubled && !state.monetization.entitlements.hasDoubleCash) {
                    DockGhostButton(
                        label = "2× AD",
                        icon = Icons.Rounded.PlayArrow,
                        accent = RashGold,
                        borderColor = RashGold.copy(alpha = 0.8f),
                        onClick = onRequestDoubleReward,
                        tag = "finish_double_reward_ad_button"
                    )
                }
                DockGhostButton(
                    label = "GARAGE",
                    icon = Icons.Rounded.Build,
                    accent = RashGold,
                    borderColor = DockBorder,
                    onClick = onOpenGarage
                )
                DockGhostButton(
                    label = "TRACKS",
                    icon = Icons.Rounded.Map,
                    accent = TextPrimary,
                    borderColor = DockBorder,
                    onClick = onOpenTracks
                )
                DockGhostButton(
                    label = "PROFILE",
                    icon = Icons.Rounded.Badge,
                    accent = RashCyan,
                    borderColor = DockBorder,
                    onClick = onOpenProfile,
                    tag = "finish_profile_button"
                )
                if (finishOv.isEndlessEligible) {
                    DockGhostButton(
                        label = "ENDLESS",
                        icon = Icons.Rounded.AllInclusive,
                        accent = RashCyan,
                        borderColor = RashCyan.copy(alpha = 0.8f),
                        onClick = onContinueEndless,
                        tag = "rash_endless_button"
                    )
                }
                DockGhostButton(
                    label = "AGAIN",
                    icon = Icons.Rounded.Refresh,
                    accent = RashGold,
                    borderColor = RashGold.copy(alpha = 0.72f),
                    onClick = onRetry,
                    tag = "rash_retry_button"
                )
                if (finishOv.hasNextTrack) {
                    RashPrimaryCta(
                        text = "NEXT",
                        trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = { onNextTrack(nextIdx) },
                        height = 48.dp,
                        fontSizeSp = 13f,
                        modifier = Modifier
                            .widthIn(min = 120.dp)
                            .testTag("rash_next_track_button")
                    )
                }
            } else {
                DockGhostButton(
                    label = "GARAGE",
                    icon = Icons.Rounded.Build,
                    accent = RashGold,
                    borderColor = DockBorder,
                    onClick = onOpenGarage
                )
                DockGhostButton(
                    label = "PROFILE",
                    icon = Icons.Rounded.Badge,
                    accent = RashCyan,
                    borderColor = DockBorder,
                    onClick = onOpenProfile,
                    tag = "busted_profile_button"
                )
                DockGhostButton(
                    label = "MENU",
                    icon = Icons.Rounded.Home,
                    accent = TextSecondary,
                    borderColor = DockBorder,
                    onClick = onGoHome
                )
                RashPrimaryCta(
                    text = "REMATCH",
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    height = 48.dp,
                    fontSizeSp = 13f,
                    modifier = Modifier
                        .widthIn(min = 148.dp)
                        .testTag("rash_fail_retry")
                )
            }
        }
    }
}

@Composable
private fun DockGhostButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    borderColor: Color,
    onClick: () -> Unit,
    tag: String? = null
) {
    OutlinedButton(
        onClick = onClick,
        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DockSurface,
            contentColor = accent
        ),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
        modifier = Modifier
            .height(48.dp)
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0x99121B2B), CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 0.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                fontFamily = DisplayFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
