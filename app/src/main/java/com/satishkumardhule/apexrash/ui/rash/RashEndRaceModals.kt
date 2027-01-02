package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RaceStatsBreakdown
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary

// Unified motorsport modal palette (consolidated with Color.kt theme tokens)
private val EndSurfaceDeep = Color(0xF00E1624)
private val EndTileBg = Color(0xF5151E2E)
private val EndBorder = Color.White.copy(alpha = 0.30f)
private val EndGold = com.satishkumardhule.apexrash.ui.theme.RashGold
private val EndEmber = com.satishkumardhule.apexrash.ui.theme.RashMagenta
private val EndCyan = com.satishkumardhule.apexrash.ui.theme.RashCyan
private val EndCrimson = com.satishkumardhule.apexrash.ui.theme.RashCrimson
private val EndEmerald = com.satishkumardhule.apexrash.ui.theme.RashGreen
private val EndTileLabelColor = Color(0xFFCED4DF) // High-contrast titanium slate for instant legibility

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
    onOpenProfile: () -> Unit,
    onRequestDoubleReward: () -> Unit = {}
) {
    val fmt = remember { java.text.NumberFormat.getIntegerInstance(java.util.Locale.US) }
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
        String.format(java.util.Locale.US, "%.1f KM", overlay.totalDistanceM.coerceAtLeast(0f) / 1000f)
    }
    val bestLapLabel = remember(overlay.bestLapSec) {
        if (overlay.bestLapSec > 0.1f) String.format(java.util.Locale.US, "%.1fs", overlay.bestLapSec) else "--"
    }
    var showFullStats by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ── Outcome Identity Row (testTag: victory_3d_scene) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("victory_3d_scene"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = heroAccent.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, heroAccent)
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
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "${overlay.place}$suffix PLACE",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.5.sp
                            ),
                            color = heroAccent,
                            maxLines = 1
                        )
                    }
                }
                Column {
                    Text(
                        text = "CIRCUIT COMPLETE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 17.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = heroAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${overlay.trackName} • ${String.format(java.util.Locale.US, "%.1fs", overlay.raceTimeSec)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Total Payout Badge
            Surface(
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                color = RashGreenSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, EndEmerald.copy(alpha = 0.85f))
            ) {
                Text(
                    text = "+$${fmt.format(overlay.totalCashEarned)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = EndEmerald,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        // ── Badges & Highlights Strip (FlowRow for guaranteed adaptive wrapping) ──
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                color = RashVoid.copy(alpha = 0.90f),
                border = BorderStroke(0.9.dp, EndBorder)
            ) {
                Text(
                    text = "${operator.callsign} • ${bike.name} • $distKmLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            ModalBadgeChip("HEAT ${overlay.heatReached}", if (overlay.heatReached >= 2) EndCrimson else EndGold, RashVoid.copy(alpha = 0.90f))
            if (overlay.newBestTime) {
                ModalBadgeChip("NEW PB", EndEmerald, RashGreenSurface.copy(alpha = 0.94f))
            }
            if (overlay.bossDefeated) {
                ModalBadgeChip("BOSS KO", EndGold, RashGoldSurface.copy(alpha = 0.94f))
            }
            if (overlay.passXpEarned > 0) {
                ModalBadgeChip("PASS +${overlay.passXpEarned} XP", EndCyan, RashCyanSurface.copy(alpha = 0.94f))
            }
        }

        // ── Cash Breakdown Strip ──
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
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PayoutIconPill(Icons.Rounded.EmojiEvents, "PRIZE", "$${fmt.format(overlay.prizeCash)}", EndGold)
                PayoutIconPill(Icons.Rounded.SportsMartialArts, "KO", "$${fmt.format(overlay.combatCash)}", EndEmber)
                if (overlay.vipCashBonus > 0) {
                    PayoutIconPill(Icons.Rounded.LocalFireDepartment, "VIP 2×", "+$${fmt.format(overlay.vipCashBonus)}", EndEmerald)
                }
                if (state.winStreak >= 1) {
                    PayoutIconPill(Icons.Rounded.LocalFireDepartment, "STREAK", "${state.winStreak}×", Color(0xFFFF8A5B))
                }
            }
        }

        // ── Newly Unlocked Badges & Daily Mission Delta ──
        val nextMission = state.monetization.dailyMissions.firstOrNull { !it.claimed }
        if (state.newlyUnlockedAchievements.isNotEmpty() || nextMission != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.newlyUnlockedAchievements.take(2).forEach { badge ->
                    ModalBadgeChip("BADGE: ${badge.title.uppercase()}", EndGold, RashGoldSurface.copy(alpha = 0.94f))
                }
                if (nextMission != null) {
                    val left = (nextMission.target - nextMission.progress).coerceAtLeast(0)
                    val missionMsg = if (left == 0) "${nextMission.title}: READY TO CLAIM" else "$left MORE FOR ${nextMission.title} (+$${nextMission.cashReward})"
                    ModalBadgeChip(missionMsg, EndCyan, RashCyanSurface.copy(alpha = 0.94f))
                }
            }
        }

        // ── Optional Rewarded Sponsor 2× Payout Button (hidden until live AdMob IDs are configured) ──
        if (com.satishkumardhule.apexrash.BuildConfig.ENABLE_LIVE_MONETIZATION &&
            overlay.adDoubleAvailable &&
            !overlay.isCashDoubled &&
            !state.monetization.entitlements.hasDoubleCash
        ) {
            OutlinedButton(
                onClick = onRequestDoubleReward,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("finish_double_reward_ad_button"),
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = EndGold.copy(alpha = 0.14f),
                    contentColor = EndGold
                ),
                border = BorderStroke(1.2.dp, EndGold.copy(alpha = 0.85f)),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = EndGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "2× PAYOUT (+$${fmt.format(overlay.totalCashEarned)}) • SPONSOR AD",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ── Always-Visible Compact 6-KPI Telemetry Strip (Zero Scroll, Zero Toggle) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("end_race_stats_grid"),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            EndStatTile("TOP SPD", "${track.displaySpeed(stats.topSpeedMph.toFloat())} ${track.speedUnitLabel}", EndCyan, Modifier.weight(1.1f))
            EndStatTile("BEST LAP", bestLapLabel, EndGold, Modifier.weight(0.95f))
            EndStatTile("HITS/KO", "${stats.hitsLanded}/${stats.takedowns}", EndEmerald, Modifier.weight(0.9f))
            EndStatTile("NEAR MISS", "${stats.nearMisses}", EndCyan, Modifier.weight(0.9f))
            EndStatTile("SHORTCUT", "${stats.shortcutsTaken}", Color(0xFFFF8A5B), Modifier.weight(0.9f))
            EndStatTile("TIME", String.format(java.util.Locale.US, "%.1fs", stats.durationSec), EndGold, Modifier.weight(0.9f))
        }

        // ── Primary Actions Row ──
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
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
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
                border = BorderStroke(1.1.dp, EndGold.copy(alpha = 0.75f)),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EndGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "AGAIN",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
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
                    fontSizeSp = 13.5f,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("rash_next_track_button")
                )
            }
        }

        // ── Secondary Navigation Row ──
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

@OptIn(ExperimentalLayoutApi::class)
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
    val failDistKm = remember(overlay.totalDistanceM) {
        String.format(java.util.Locale.US, "%.1f KM", overlay.totalDistanceM.coerceAtLeast(0f) / 1000f)
    }
    var showFullStats by remember { mutableStateOf(false) }
    val topDisplaySpd = maxOf(stats.topSpeedMph, overlay.bestSpeedMph)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ── Outcome Identity Row (testTag: busted_illustration / wrecked_3d_scene) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(if (isBusted) "busted_illustration" else "wrecked_3d_scene"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = if (isBusted) Color(0xE8B91C1C) else Color(0xE8C2410C),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isBusted) Icons.Rounded.Gavel else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (isBusted) "BUSTED!" else "WRECKED!",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.5.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Column {
                    Text(
                        text = if (isBusted) "PURSUIT TERMINATED" else "VEHICLE TOTALED",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 17.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = frameAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBusted) "Boxed in by highway interceptors" else "Structural integrity dropped to 0%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                color = RashVoid.copy(alpha = 0.90f),
                border = BorderStroke(0.9.dp, EndBorder)
            ) {
                Text(
                    text = "LAP ${overlay.lapsCompleted}/${overlay.totalLaps}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EndCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // ── Pilot / Track Subtitle & Badges Strip (FlowRow for guaranteed adaptive wrapping) ──
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                color = RashVoid.copy(alpha = 0.90f),
                border = BorderStroke(0.9.dp, EndBorder)
            ) {
                Text(
                    text = "${operator.callsign} • ${overlay.trackName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            ModalBadgeChip("HEAT ${overlay.heatReached}", EndCrimson, RashVoid.copy(alpha = 0.90f))
            ModalBadgeChip("${overlay.takedowns} KO", EndGold, RashGoldSurface.copy(alpha = 0.94f))
            ModalBadgeChip("SALVAGE +$${overlay.cashKept}", EndEmerald, RashGreenSurface.copy(alpha = 0.94f))
            if (overlay.passXpEarned > 0) {
                ModalBadgeChip("PASS +${overlay.passXpEarned} XP", EndCyan, RashCyanSurface.copy(alpha = 0.94f))
            }
        }

        // ── Always-Visible Compact 6-KPI Telemetry Strip (Zero Scroll, Zero Toggle) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("end_race_stats_grid"),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            EndStatTile("TOP SPD", "${track.displaySpeed(topDisplaySpd.toFloat())} ${track.speedUnitLabel}", EndCyan, Modifier.weight(1.1f))
            EndStatTile("DISTANCE", failDistKm, EndGold, Modifier.weight(0.95f))
            EndStatTile("PROGRESS", "${overlay.progressPct}%", EndCyan, Modifier.weight(0.9f))
            EndStatTile("HITS/KO", "${stats.hitsLanded}/${stats.takedowns}", EndEmerald, Modifier.weight(0.9f))
            EndStatTile("COPS HIT", "${stats.speedTrapsHit}/${stats.copsHit}", EndEmber, Modifier.weight(0.9f))
            EndStatTile("HEAT", "LV ${overlay.heatReached}", if (isBusted || overlay.heatReached >= 2) EndCrimson else EndEmerald, Modifier.weight(0.85f))
        }

        // ── Primary Action: REMATCH ──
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

        // ── Secondary Actions Row ──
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
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                ),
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
            EndStatTile(kpi1Label, kpi1Value, kpi1Accent, Modifier.weight(1.15f))
            EndStatTile(kpi2Label, kpi2Value, kpi2Accent, Modifier.weight(0.95f))
            EndStatTile(kpi3Label, kpi3Value, kpi3Accent, Modifier.weight(1.05f))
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
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (expanded) "LESS" else "MORE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ),
                        color = if (expanded) EndCyan else TextSecondary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Hide full stats" else "Show full stats",
                        tint = if (expanded) EndCyan else TextSecondary,
                        modifier = Modifier.size(15.dp)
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
                EndStatTile("NEAR MISS", "${stats.nearMisses}", EndEmerald, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                EndStatTile("SHORTCUT", "${stats.shortcutsTaken}", Color(0xFFFF8A5B), Modifier.weight(1f))
                EndStatTile("COPS HIT", "${stats.speedTrapsHit}/${stats.copsHit}", EndEmber, Modifier.weight(1f))
                EndStatTile(
                    if (progressPct < 100) "PROGRESS" else "RACE TIME",
                    if (progressPct < 100) "${progressPct}%" else String.format(java.util.Locale.US, "%.1fs", stats.durationSec),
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EndTileLabelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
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
                fontSize = 9.5.sp,
                letterSpacing = 0.7.sp,
                fontWeight = FontWeight.Bold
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
        border = BorderStroke(1.1.dp, EndBorder),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                letterSpacing = 0.4.sp,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
