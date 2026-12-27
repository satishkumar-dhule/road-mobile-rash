package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.draw.drawWithCache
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
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashStoryline
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.rash.scene3d.RashScene3DView
import com.satishkumardhule.apexrash.ui.rash.scene3d.Scene3DMode
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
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
    listOf(EndCrimson, Color(0xFF4A90C2), EndCrimson)
)
private val BustedScrimBrush = Brush.verticalGradient(
    0f to Color(0x18000000),
    0.55f to Color(0x400B0D10),
    1f to Color(0xE80B0D10)
)
private val VictoryGlowBrush = Brush.radialGradient(
    listOf(Color(0x48E5B23A), Color(0x00E5B23A))
)
private val IllegalGlowBrush = Brush.radialGradient(
    listOf(Color(0x48D9303E), Color(0x00D9303E))
)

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
    val isPodium = overlay.place <= 3
    val heroAccent = when {
        stats.wasIllegalRace -> EndCrimson
        isPodium -> EndGold
        else -> EndEmerald
    }
    val nextIdx = (overlay.trackIndex + 1).coerceAtMost(RashCatalog.tracks.lastIndex)
    val nextTrack = remember(nextIdx) { RashCatalog.tracks[nextIdx] }
    val nextEntryFee = RashStoryline.entryFeeCash(nextTrack, state.riderProfile.licenseStatus, state.cash)
    val retryFee = RashStoryline.entryFeeCash(track, state.riderProfile.licenseStatus, state.cash)

    val operator = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val bike = remember(state.playerBikeId) { RashCatalog.bikeById(state.playerBikeId) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Live 3D Tactical Rider Victory Showcase (equipped operator, bike & weapon!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 4.dp, bottomStart = 4.dp))
                .border(1.4.dp, heroAccent.copy(alpha = 0.85f), CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 4.dp, bottomStart = 4.dp))
        ) {
            RashScene3DView(
                mode = Scene3DMode.VICTORY,
                operator = operator,
                bike = bike,
                weapon = state.equippedWeapon,
                calmMode = state.calmMode,
                modifier = Modifier
                    .matchParentSize()
                    .testTag("victory_3d_scene")
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(BustedScrimBrush)
            )
            Surface(
                shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                color = Color(0xDC080B16),
                border = BorderStroke(0.9.dp, EndCyan.copy(alpha = 0.72f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            ) {
                Text(
                    text = "3D • DRAG",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp, letterSpacing = 0.7.sp),
                    color = EndCyan,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Surface(
                shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                color = Color(0xDC080B16),
                border = BorderStroke(0.9.dp, heroAccent.copy(alpha = 0.72f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = "${operator.callsign} • ${bike.name}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp, letterSpacing = 0.6.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Horizontal Podium Hero saves ~60dp vertically so modal stays compact
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(if (stats.wasIllegalRace) IllegalGlowBrush else VictoryGlowBrush, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (stats.wasIllegalRace) Color(0xFF2B101B) else Color(0xFF2A1D09))
                        .border(1.8.dp, heroAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = heroAccent,
                        modifier = Modifier.size(25.dp)
                    )
                }
                if (isPodium) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                onDrawBehind {
                                    drawVictory3DPodium(overlay.place, heroAccent, 0f)
                                }
                            }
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
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0A241B),
                border = BorderStroke(1.2.dp, EndEmerald.copy(alpha = 0.78f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (stats.wasIllegalRace) "BLACK MKT" else "PAYOUT",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.8.sp),
                        color = if (stats.wasIllegalRace) EndEmber else EndEmerald.copy(alpha = 0.85f),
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
            shape = RoundedCornerShape(13.dp),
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
                if (overlay.dailyBountyBonus > 0) {
                    PayoutIconPill(
                        icon = Icons.Rounded.FlashOn,
                        label = "BOUNTY",
                        value = "+$${overlay.dailyBountyBonus}",
                        accent = EndCyan
                    )
                }
                if (overlay.newBestTime) {
                    ModalBadgeChip("NEW PB", EndEmerald, Color(0xD80A261B))
                }
                if (stats.wasIllegalRace) {
                    ModalBadgeChip("+35% ILLEGAL", EndCrimson, Color(0xD82E0F18))
                }
                if (stats.licenseJustConfiscated) {
                    ModalBadgeChip("CONFISCATED", EndCrimson, Color(0xD83B0B14))
                }
            }
        }

        // Ultra-compact 3x2 stats breakdown
        RaceStatsBreakdownGrid(
            stats = stats,
            speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
            progressPct = 100
        )

        // Short Storyline Handler Dispatch (capped to 2 lines so card never bloats)
        if (stats.storyDispatch.isNotBlank()) {
            StoryDispatchBox(
                text = stats.storyDispatch,
                accent = if (stats.licenseJustConfiscated) EndCrimson else EndCyan,
                maxLines = 2
            )
        }

        // Primary action row: REMATCH is ALWAYS visible even when hasNextTrack == true!
        if (overlay.hasNextTrack) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(0.92f)
                        .height(50.dp)
                        .testTag("rash_retry_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = EndTileBg,
                        contentColor = EndGold
                    ),
                    border = BorderStroke(1.2.dp, EndGold.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EndGold, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "REMATCH",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                RashPrimaryCta(
                    text = if (nextEntryFee > 0) "NEXT $${nextEntryFee}" else "NEXT",
                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = { onNextTrack(nextIdx) },
                    height = 50.dp,
                    fontSizeSp = 14f,
                    modifier = Modifier
                        .weight(1.28f)
                        .testTag("rash_next_track_button")
                )
            }
        } else {
            RashPrimaryCta(
                text = if (retryFee > 0) "REMATCH • $${retryFee}" else "REMATCH",
                leadingIcon = Icons.Rounded.Refresh,
                onClick = onRetry,
                height = 50.dp,
                fontSizeSp = 14f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rash_retry_button")
            )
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
    val isConfiscated = stats.licenseStatusAfter == RashLicenseStatus.CONFISCATED

    val coachingTip = when {
        isBusted && isConfiscated -> "Pay bail in Profile or run illegal cash races."
        isBusted -> "Keep moving — kick interceptors off your flank."
        else -> "Dodge oncoming lanes • Upgrade Armor in Garage."
    }

    val operator = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val bike = remember(state.playerBikeId) { RashCatalog.bikeById(state.playerBikeId) }
    val sceneMode = if (isBusted) Scene3DMode.BUSTED else Scene3DMode.WRECKED
    val frameAccent = if (isBusted) EndCrimson else EndEmber
    val frameShape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp, topEnd = 4.dp, bottomStart = 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Interactive Live 3D Tactical Rider Scene for BOTH BUSTED and WRECKED!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(174.dp)
                .clip(frameShape)
                .border(width = 1.8.dp, brush = if (isBusted) BustedFrameBrush else Brush.horizontalGradient(listOf(EndEmber, EndCrimson, EndGold)), shape = frameShape)
                .testTag(if (isBusted) "busted_illustration" else "wrecked_3d_scene")
        ) {
            RashScene3DView(
                mode = sceneMode,
                operator = operator,
                bike = bike,
                weapon = state.equippedWeapon,
                calmMode = state.calmMode,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(BustedScrimBrush)
            )
            Surface(
                shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp),
                color = if (isBusted) Color(0xE8B91C1C) else Color(0xE8C2410C),
                border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.88f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(9.dp)
                    .rotate(-3.5f)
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
                shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                color = Color(0xDC080B16),
                border = BorderStroke(0.9.dp, EndCyan.copy(alpha = 0.72f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
            ) {
                Text(
                    text = "3D • DRAG",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp, letterSpacing = 0.7.sp),
                    color = EndCyan,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Surface(
                shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                color = Color(0xD8080B12),
                border = BorderStroke(1.dp, frameAccent.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = "${operator.callsign} • ${overlay.trackName} • ${overlay.progressPct}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (isConfiscated && isBusted) {
                Surface(
                    shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                    color = Color(0xEC160812),
                    border = BorderStroke(1.1.dp, EndCrimson),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = EndCrimson, modifier = Modifier.size(12.dp))
                        Text(
                            text = "CONFISCATED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = Color(0xFFFFB4C2),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Compact cash delta chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (isBusted) {
                ModalBadgeChip("BAIL -$${stats.bailOrFinePaid}", Color(0xFFFF8FA3), Color(0xD8320E18))
            } else {
                ModalBadgeChip("${overlay.takedowns} KO", EndGold, Color(0xD82B1D0A))
            }
            ModalBadgeChip("SALVAGE +$${overlay.cashKept}", EndEmerald, Color(0xD80A241B))
        }

        // Short & punchy 1-line icon coaching tip (zero paragraphs!)
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = EndSurfaceDeep,
            border = BorderStroke(0.9.dp, (if (isBusted) EndCrimson else EndEmber).copy(alpha = 0.50f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("story_dispatch_box")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = EndGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = coachingTip,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 11.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Ultra-compact 3x2 breakdown
        RaceStatsBreakdownGrid(
            stats = stats,
            speedDisplay = "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}",
            progressPct = overlay.progressPct
        )

        // Instant REMATCH primary CTA
        RashPrimaryCta(
            text = when {
                retryFee > 0 && state.cash >= retryFee -> "REMATCH • $${retryFee}"
                retryFee > 0 -> "SCRAP REMATCH"
                else -> "REMATCH"
            },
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

@Composable
private fun PayoutIconPill(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.58f))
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
private fun RaceStatsBreakdownGrid(
    stats: RaceStatsBreakdown,
    speedDisplay: String,
    progressPct: Int
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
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
                val licColor = stats.licenseStatusAfter.accent
                EndStatTile(
                    if (progressPct < 100) "PTS" else "LIC PTS",
                    if (progressPct < 100) "+${stats.penaltyPointsAdded} • ${progressPct}%" else "${stats.licensePointsAfter}/12",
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
        shape = RoundedCornerShape(9.dp),
        color = EndTileBg,
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.28f)),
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
private fun StoryDispatchBox(
    text: String,
    accent: Color,
    maxLines: Int = 2
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = EndSurfaceDeep,
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("story_dispatch_box")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(Icons.Rounded.Badge, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = BodyFontFamily, fontSize = 10.5.sp),
                color = Color(0xFFD5DFEE),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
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
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = EndTileBg,
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, EndBorder),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                letterSpacing = 0.4.sp,
                fontSize = 10.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
