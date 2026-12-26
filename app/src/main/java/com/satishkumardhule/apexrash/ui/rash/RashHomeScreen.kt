package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashStoryline
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RashHomeScreen(
    state: RashUiState,
    onRace: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenControls: () -> Unit = {},
    onToggleMusic: () -> Unit = {}
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val bike = remember(state.playerBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
    }
    val operator = remember(state.selectedOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first()
    }
    val profile = state.riderProfile
    val isConfiscated = profile.licenseStatus == RashLicenseStatus.CONFISCATED
    val entryFee = remember(track, profile.licenseStatus, state.cash) {
        RashStoryline.entryFeeCash(track, profile.licenseStatus, state.cash)
    }

    val backdropBrush = remember(operator.accentColor) {
        Brush.radialGradient(
            0f to operator.accentColor.copy(alpha = 0.24f),
            0.52f to RashSurface,
            1f to RashVoid
        )
    }
    val heroBorderBrush = remember(operator.accentColor, bike.accentColor) {
        Brush.linearGradient(
            listOf(
                operator.accentColor.copy(alpha = 0.85f),
                RashBorder,
                RashGold.copy(alpha = 0.58f)
            )
        )
    }
    val bountyFrac = remember(state.dailyBountyDone, state.dailyBountyProgress, state.dailyBountyTarget) {
        when {
            state.dailyBountyDone -> 1f
            state.dailyBountyTarget > 0 -> (state.dailyBountyProgress.toFloat() / state.dailyBountyTarget.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isShort = maxHeight < 650.dp
            val isNarrow = maxWidth < 380.dp
            val gap = if (isShort) 6.dp else 9.dp
            val hPad = if (isNarrow) 12.dp else 16.dp
            val vPad = if (isShort) 6.dp else 10.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Compact single-row cockpit top bar: Tier/License pill | Cash | Mute | Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val licAccent = profile.licenseStatus.accent
                    Surface(
                        onClick = onOpenProfile,
                        shape = RoundedCornerShape(999.dp),
                        color = if (isConfiscated) RashDangerSurface else RashSurfaceGlass,
                        border = BorderStroke(1.dp, licAccent.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = 48.dp)
                            .testTag("rash_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isConfiscated) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = RashCrimsonSoft,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(licAccent)
                                )
                            }
                            Text(
                                text = if (isConfiscated) {
                                    "REVOKED • T${track.difficultyTier}"
                                } else {
                                    "T${track.difficultyTier} • ACT ${profile.storyChapter}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = if (isConfiscated) RashCrimsonSoft else licAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.size(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RashCashPill(formattedCash = fmt.format(state.cash))
                        RashPillIconButton(
                            icon = if (state.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                            contentDescription = if (state.musicEnabled) "Mute music" else "Unmute music",
                            onClick = onToggleMusic,
                            tint = if (state.musicEnabled) RashCyan else TextMuted,
                            borderColor = if (state.musicEnabled) RashCyan.copy(alpha = 0.50f) else RashBorder,
                            bgColor = RashSurfaceGlass,
                            iconSize = 20.dp,
                            tag = "rash_quick_mute_button"
                        )
                        RashPillIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = stringResource(id = R.string.cd_controls_button),
                            onClick = onOpenControls,
                            tint = RashCyan,
                            borderColor = RashCyan.copy(alpha = 0.45f),
                            bgColor = RashSurfaceGlass,
                            iconSize = 20.dp,
                            tag = "rash_controls_button"
                        )
                    }
                }

                // Hero Bike Showcase Card (absorbs remaining vertical space -> zero scroll at 360x640)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = RashSurface,
                    border = BorderStroke(1.25.dp, heroBorderBrush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 176.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeBikeStudioStage(
                            bike = bike,
                            operatorAccent = operator.accentColor,
                            isCompact = isShort,
                            winStreak = state.winStreak,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_3d_stage")
                        )

                        // Top subtle scrim for operator & bike badges
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color(0x9905080F),
                                        1f to Color.Transparent
                                    )
                                )
                        )

                        // Top-left operator badge
                        Surface(
                            onClick = onOpenGarage,
                            shape = RoundedCornerShape(13.dp),
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, operator.accentColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .heightIn(min = 42.dp)
                                .widthIn(max = 152.dp)
                                .testTag("home_operator_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(operator.accentColor)
                                )
                                Column {
                                    Text(
                                        text = operator.callsign,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = DisplayFontFamily,
                                            letterSpacing = 0.9.sp
                                        ),
                                        color = operator.accentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = operator.perkSummary.substringBefore(" •"),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Top-right equipped bike pill
                        Surface(
                            onClick = onOpenGarage,
                            shape = RoundedCornerShape(13.dp),
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, bike.accentColor.copy(alpha = 0.60f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .heightIn(min = 42.dp)
                                .widthIn(max = 156.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = bike.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(bike.vehicleClass.badgeColor)
                                    )
                                    Text(
                                        text = bike.vehicleClass.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            letterSpacing = 0.7.sp
                                        ),
                                        color = bike.vehicleClass.badgeColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Bottom lockup: brand title + clickable circuit chip + 3 compact stat chips
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.38f to Color(0xCC080B12),
                                        1f to Color(0xF5080B12)
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = if (isShort) 8.dp else 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.rash_title),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = if (isShort) 24.sp else 28.sp,
                                            letterSpacing = 2.2.sp
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    // Direct circuit switcher chip (visual side cue replaces jargon)
                                    Surface(
                                        onClick = onOpenTracks,
                                        shape = RoundedCornerShape(999.dp),
                                        color = RashSurfaceElevated.copy(alpha = 0.92f),
                                        border = BorderStroke(1.dp, track.accent.copy(alpha = 0.65f)),
                                        modifier = Modifier.widthIn(min = 64.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Flag,
                                                contentDescription = null,
                                                tint = track.accent,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "T${track.difficultyTier} ${if (track.isLeftHandTraffic) "←L" else "R→"}",
                                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                    letterSpacing = 0.4.sp
                                                ),
                                                color = track.accent,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompactStatChip(
                                        label = "KO",
                                        value = state.totalTakedowns.toString(),
                                        icon = Icons.Rounded.Whatshot,
                                        accentColor = RashAmber,
                                        surfaceColor = RashSurfaceElevated.copy(alpha = 0.88f),
                                        borderColor = RashAmber.copy(alpha = 0.35f),
                                        compact = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactStatChip(
                                        label = track.speedUnitLabel,
                                        value = track.displaySpeed(state.topSpeedEver.toFloat()).toString(),
                                        icon = Icons.Rounded.Speed,
                                        accentColor = RashCyan,
                                        surfaceColor = RashSurfaceElevated.copy(alpha = 0.88f),
                                        borderColor = RashCyan.copy(alpha = 0.35f),
                                        compact = true,
                                        modifier = Modifier.weight(1.15f)
                                    )
                                    CompactStatChip(
                                        label = "WIN",
                                        value = "×${state.winStreak}",
                                        icon = Icons.Rounded.EmojiEvents,
                                        accentColor = if (state.winStreak >= 2) RashGreen else RashGold,
                                        surfaceColor = RashSurfaceElevated.copy(alpha = 0.88f),
                                        borderColor = (if (state.winStreak >= 2) RashGreen else RashGold).copy(alpha = 0.35f),
                                        compact = true,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact visual daily mission pill (real progress bar — 0/3 renders cleanly at 0%)
                EmotionBannerPill(
                    text = state.dailyBountyTitle,
                    icon = if (state.dailyBountyDone) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                    tone = if (state.dailyBountyDone) RashTone.EMERALD else RashTone.GOLD,
                    trailingText = if (state.dailyBountyDone) {
                        "DONE"
                    } else {
                        "${state.dailyBountyProgress}/${state.dailyBountyTarget} • +$${state.dailyBountyReward}"
                    },
                    progress = bountyFrac,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_daily_bounty")
                )

                if (state.entryErrorMessage != null) {
                    EmotionBannerPill(
                        text = state.entryErrorMessage,
                        icon = Icons.Rounded.Warning,
                        tone = RashTone.DANGER,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_entry_error_banner")
                    )
                }

                // Pinned Thumb-Zone Action Dock
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
                ) {
                    StickyPrimaryCta(
                        text = when {
                            isConfiscated -> "ILLEGAL RACE"
                            else -> stringResource(id = R.string.rash_action_race)
                        },
                        subtitle = when {
                            isConfiscated && entryFee > 0 -> "FEE $${entryFee} • ${track.name}"
                            isConfiscated -> "SCRAP RUN • $0"
                            else -> track.name
                        },
                        onClick = onRace,
                        tone = if (isConfiscated) RashTone.DANGER else RashTone.EMBER,
                        leadingIcon = Icons.Rounded.Flag,
                        trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        height = if (isShort) 52.dp else 58.dp,
                        tag = "rash_race_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 4.dp else 8.dp)
                    ) {
                        ActionIconBadge(
                            icon = Icons.Rounded.Build,
                            label = stringResource(id = R.string.rash_action_garage),
                            onClick = onOpenGarage,
                            accentColor = RashCyan,
                            tag = "rash_garage_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Map,
                            label = stringResource(id = R.string.rash_action_tracks),
                            onClick = onOpenTracks,
                            accentColor = RashGold,
                            tag = "rash_tracks_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Badge,
                            label = stringResource(id = R.string.rash_action_profile),
                            onClick = onOpenProfile,
                            accentColor = profile.licenseStatus.accent,
                            contentColor = if (isConfiscated) RashCrimsonSoft else TextPrimary,
                            borderColor = profile.licenseStatus.accent.copy(alpha = if (isConfiscated) 0.72f else 0.40f),
                            showDot = isConfiscated,
                            tag = "rash_profile_quick_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Settings,
                            label = stringResource(id = R.string.cd_settings_button).uppercase(Locale.US),
                            onClick = onOpenSettings,
                            accentColor = RashAmber,
                            tag = "rash_settings_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBikeStudioStage(
    bike: RashBikeSpec,
    operatorAccent: Color,
    isCompact: Boolean,
    winStreak: Int = 0,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "home_bike_idle")
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bike_sway"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val stageBgBrush = remember {
        Brush.verticalGradient(
            0f to Color(0xFF0A101B),
            0.55f to Color(0xFF131D2E),
            1f to Color(0xFF070A10)
        )
    }
    val ambientGlowBrush = remember(bike.id, operatorAccent) {
        Brush.radialGradient(
            0f to bike.accentColor.copy(alpha = 0.34f),
            0.48f to operatorAccent.copy(alpha = 0.16f),
            1f to Color.Transparent
        )
    }
    val bikeRimBrush = remember(bike.id) {
        Brush.radialGradient(
            0f to bike.primaryColor.copy(alpha = 0.34f),
            0.55f to bike.accentColor.copy(alpha = 0.14f),
            1f to Color.Transparent
        )
    }
    val innerStroke = remember { Stroke(width = 2.2f) }
    val outerStroke = remember { Stroke(width = 1.2f) }

    Box(
        modifier = modifier.background(stageBgBrush),
        contentAlignment = Alignment.Center
    ) {
        // Cached ambient radial halo shifted smoothly on the render thread
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = sway * 12f
                    alpha = glowPulse
                }
                .background(ambientGlowBrush)
        )

        // Cached static studio perspective lines, turntable rings & contact shadow
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val floorY = h * 0.72f
                    val lineColor = bike.accentColor.copy(alpha = 0.08f)
                    val gridColor = Color(0x229FB0C4)
                    val ringW = w * 0.66f
                    val ringH = h * 0.14f
                    val shW = w * 0.38f
                    val shH = h * 0.06f
                    val shadowBrush = Brush.radialGradient(
                        0f to Color(0xCC000000),
                        0.7f to Color(0x55000000),
                        1f to Color.Transparent,
                        center = Offset(cx, floorY),
                        radius = shW * 0.56f
                    )

                    onDrawBehind {
                        drawHome3DPodium(bike.accentColor, operatorAccent, winStreak, 0f)
                        for (i in 0 until 5) {
                            val yOff = h * (0.14f + i * 0.12f)
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, yOff + 24f),
                                end = Offset(w, yOff - 24f),
                                strokeWidth = 1.4f
                            )
                        }
                        for (step in -3..3) {
                            drawLine(
                                color = gridColor,
                                start = Offset(cx + step * w * 0.06f, h * 0.52f),
                                end = Offset(cx + step * w * 0.25f, h),
                                strokeWidth = 1.2f
                            )
                        }
                        drawOval(
                            color = bike.accentColor.copy(alpha = 0.34f),
                            topLeft = Offset(cx - ringW * 0.5f, floorY - ringH * 0.5f),
                            size = Size(ringW, ringH),
                            style = innerStroke
                        )
                        drawOval(
                            color = operatorAccent.copy(alpha = 0.22f),
                            topLeft = Offset(cx - ringW * 0.64f, floorY - ringH * 0.66f),
                            size = Size(ringW * 1.28f, ringH * 1.32f),
                            style = outerStroke
                        )
                        drawOval(
                            brush = shadowBrush,
                            topLeft = Offset(cx - shW * 0.5f, floorY - shH * 0.5f),
                            size = Size(shW, shH)
                        )
                    }
                }
        )

        // Hero bike silhouette with subtle hover breathing & rim aura
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (isCompact) 38.dp else 44.dp,
                    bottom = if (isCompact) 78.dp else 94.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCompact) 160.dp else 210.dp)
                    .graphicsLayer { alpha = glowPulse }
                    .background(bikeRimBrush)
            )
            Image(
                painter = painterResource(id = R.drawable.img_char_player_bike),
                contentDescription = "${bike.name} ${bike.vehicleClass.shortLabel} showcase",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.90f)
                    .graphicsLayer {
                        translationX = sway * 7f
                        translationY = sway * sway * -4f
                        rotationZ = sway * 1.6f
                        scaleX = 1f + 0.015f * glowPulse
                        scaleY = 1f + 0.015f * glowPulse
                    }
            )
        }
    }
}
