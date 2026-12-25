package com.example.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.rash.RaceStatsBreakdown
import com.example.rash.RashCatalog
import com.example.rash.RashLicenseStatus
import com.example.rash.RashOverlay
import com.example.rash.RashStoryline
import com.example.rash.RashUiState
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val AmberGold = Color(0xFFFFB74D)
private val AmberLight = Color(0xFFFFCF6E)
private val CyanPulse = Color(0xFF4BE3FF)
private val CrimsonAlert = Color(0xFFFF4B4B)
private val EmeraldWin = Color(0xFF62F5A8)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RashRaceFinishModal(
    state: RashUiState,
    overlay: RashOverlay.RaceFinish,
    onNextTrack: (Int) -> Unit,
    onRetry: () -> Unit,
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

    Column(
        modifier = Modifier
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(if (stats.wasIllegalRace) Color(0xFF2B111C) else Color(0xFF2B1C0E))
                .border(1.5.dp, if (stats.wasIllegalRace) Color(0xFFFF4D6D) else AmberLight, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (stats.wasIllegalRace) Color(0xFFFF4D6D) else AmberLight,
                modifier = Modifier.size(28.dp)
            )
        }

        Text(
            text = "${overlay.place}$suffix PLACE!",
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = DisplayFontFamily),
            color = if (overlay.place <= 3) AmberLight else TextPrimary
        )
        Text(
            text = "${overlay.trackName} • ${String.format(Locale.US, "%.1fs", overlay.raceTimeSec)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        // Cash Payout Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0E141F),
            border = BorderStroke(1.dp, Color(0xFF2A3648)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (stats.wasIllegalRace) "ILLEGAL BLACK-MARKET PAYOUT" else "TOTAL EARNED",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = if (stats.wasIllegalRace) Color(0xFFFF8F2B) else TextSecondary
                )
                Text(
                    text = "+$${fmt.format(overlay.totalCashEarned)}",
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = DisplayFontFamily),
                    color = EmeraldWin
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (stats.wasIllegalRace) {
                        ModalBadgeChip("ILLEGAL +35%", Color(0xFFFF4D6D), Color(0xD82E0F18))
                    }
                    if (overlay.newBestTime) {
                        ModalBadgeChip("NEW PB!", EmeraldWin, Color(0xD80A261B))
                    }
                    if (overlay.bossDefeated) {
                        ModalBadgeChip("BOSS KO!", Color(0xFFFFD166), Color(0xD83B1A06))
                    }
                    if (overlay.dailyBountyBonus > 0) {
                        ModalBadgeChip("BOUNTY +$${overlay.dailyBountyBonus}", CyanPulse, Color(0xD80A2130))
                    }
                    if (stats.licenseJustConfiscated) {
                        ModalBadgeChip("LICENSE CONFISCATED!", CrimsonAlert, Color(0xD83B0B14))
                    }
                }
            }
        }

        // Comprehensive 6-Cell Post-Race Stats Breakdown
        RaceStatsBreakdownGrid(
            stats = stats,
            speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
            progressPct = 100
        )

        // Storyline Handler Dispatch
        if (stats.storyDispatch.isNotBlank()) {
            StoryDispatchBox(text = stats.storyDispatch, accent = if (stats.licenseJustConfiscated) CrimsonAlert else CyanPulse)
        }

        val nextIdx = (overlay.trackIndex + 1).coerceAtMost(RashCatalog.tracks.lastIndex)
        val nextTrack = RashCatalog.tracks[nextIdx]
        val nextEntryFee = RashStoryline.entryFeeCash(nextTrack, state.riderProfile.licenseStatus, state.cash)

        if (overlay.hasNextTrack) {
            RashPrimaryCta(
                text = if (nextEntryFee > 0) "NEXT ILLEGAL • $${nextEntryFee}" else "NEXT TRACK",
                leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                onClick = { onNextTrack(nextIdx) },
                modifier = Modifier.fillMaxWidth().testTag("rash_next_track_button")
            )
        } else {
            val retryFee = RashStoryline.entryFeeCash(track, state.riderProfile.licenseStatus, state.cash)
            RashPrimaryCta(
                text = if (retryFee > 0) "RACE ILLEGAL • $${retryFee}" else "RACE AGAIN",
                leadingIcon = Icons.Rounded.Refresh,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().testTag("rash_retry_button")
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalSecondaryButton("PROFILE", onOpenProfile, CyanPulse, Modifier.weight(1f).testTag("finish_profile_button"))
            ModalSecondaryButton("GARAGE", onOpenGarage, AmberLight, Modifier.weight(1f))
            ModalSecondaryButton("TRACKS", onOpenTracks, TextPrimary, Modifier.weight(1f))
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
    val retryFee = RashStoryline.entryFeeCash(track, state.riderProfile.licenseStatus, state.cash)

    Column(
        modifier = Modifier
            .heightIn(max = 650.dp)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isBusted) {
            // Iconic Road Rash-style BUSTED arrest key art banner + strobe border
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(id = R.drawable.img_busted_scene)
            } else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                        width = 1.6.dp,
                        brush = Brush.horizontalGradient(listOf(CrimsonAlert, Color(0xFF38BDF8), CrimsonAlert)),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_busted_scene,
                    contentDescription = "Rider busted by highway patrol beside sportbike",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .testTag("busted_illustration")
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x22000000),
                                0.55f to Color(0x33080B12),
                                1f to Color(0xDD080B12)
                            )
                        )
                )
                // Stamped BUSTED! Header
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xE0B91C1C),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .rotate(-4f)
                ) {
                    Text(
                        text = "BUSTED!",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 2.4.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                if (stats.licenseStatusAfter == RashLicenseStatus.CONFISCATED) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xE6140A12),
                        border = BorderStroke(1.2.dp, CrimsonAlert),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(14.dp))
                            Text(
                                text = "LICENSE CONFISCATED",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp, letterSpacing = 0.9.sp),
                                color = Color(0xFFFFB4C0)
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2B1014))
                    .border(1.5.dp, CrimsonAlert, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(28.dp))
            }
            Text(
                text = overlay.reason,
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 2.5.sp),
                color = CrimsonAlert
            )
        }

        Text(
            text = "${overlay.trackName} • ${overlay.progressPct}% complete",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        if (isBusted) {
            Text(
                text = "Bail Fined: -$${stats.bailOrFinePaid} • Combat Salvage: +$${overlay.cashKept}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                color = if (stats.bailOrFinePaid > overlay.cashKept) Color(0xFFFF9EA8) else EmeraldWin
            )
        } else {
            Text(
                text = "Salvaged $${overlay.cashKept} from ${overlay.takedowns} takedowns",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                color = EmeraldWin
            )
        }

        RaceStatsBreakdownGrid(
            stats = stats,
            speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
            progressPct = overlay.progressPct
        )

        if (stats.storyDispatch.isNotBlank()) {
            StoryDispatchBox(text = stats.storyDispatch, accent = CrimsonAlert)
        }

        RashPrimaryCta(
            text = when {
                retryFee > 0 && state.cash >= retryFee -> "ILLEGAL RETRY • $${retryFee}"
                retryFee > 0 -> "SCRAP RETRY"
                else -> "RETRY RACE"
            },
            leadingIcon = Icons.Rounded.Refresh,
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().testTag("rash_fail_retry")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalSecondaryButton("PROFILE", onOpenProfile, CyanPulse, Modifier.weight(1f).testTag("busted_profile_button"))
            ModalSecondaryButton("GARAGE", onOpenGarage, AmberLight, Modifier.weight(1f))
            ModalSecondaryButton("MENU", onGoHome, TextSecondary, Modifier.weight(1f))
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
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0C121D),
        border = BorderStroke(0.9.dp, Color(0xFF233044)),
        modifier = Modifier.fillMaxWidth().testTag("end_race_stats_grid")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EndStatTile("TOP SPEED", speedDisplay, CyanPulse, Modifier.weight(1f))
                EndStatTile("HITS / KOs", "${stats.hitsLanded} / ${stats.takedowns}", AmberGold, Modifier.weight(1f))
                EndStatTile("NEAR MISS", "${stats.nearMisses}", EmeraldWin, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EndStatTile("SHORTCUTS", "${stats.shortcutsTaken}", Color(0xFFF4A261), Modifier.weight(1f))
                EndStatTile("TRAPS / COPS", "${stats.speedTrapsHit} / ${stats.copsHit}", Color(0xFFFF8F2B), Modifier.weight(1f))
                val licColor = stats.licenseStatusAfter.accent
                EndStatTile(
                    if (progressPct < 100) "PTS / DIST" else "LIC POINTS",
                    if (progressPct < 100) "+${stats.penaltyPointsAdded} • ${progressPct}%" else "${stats.licensePointsAfter}/12 (+${stats.penaltyPointsAdded})",
                    licColor,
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
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF121927),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.5.sp),
                color = TextSecondary,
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
private fun StoryDispatchBox(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0B1018),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth().testTag("story_dispatch_box")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Badge, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = BodyFontFamily),
                color = Color(0xFFD5DFEE)
            )
        }
    }
}

@Composable
private fun ModalBadgeChip(text: String, accent: Color, bg: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.85f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp, letterSpacing = 0.8.sp),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ModalSecondaryButton(
    label: String,
    onClick: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF151B26),
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, Color(0x32FFFFFF))
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                letterSpacing = 0.7.sp,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
}
