package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val RashAmber = Color(0xFFFF8F2B)
private val RashAmberBright = Color(0xFFFFCF6E)
private val RashInk = Color(0xFF14110E)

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
    val track = remember(state.selectedTrackIndex) { RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() } }
    val bike = remember(state.playerBikeId) { RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first() }
    val operator = remember(state.selectedOperatorId) { RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first() }
    val profile = state.riderProfile
    val isConfiscated = profile.licenseStatus == RashLicenseStatus.CONFISCATED
    val entryFee = RashStoryline.entryFeeCash(track, profile.licenseStatus, state.cash)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0E14))
    ) {
        // Full-bleed studio backdrop gradient behind the 2D hero bike showcase
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0f to operator.accentColor.copy(alpha = 0.22f),
                        0.48f to Color(0xFF101620),
                        1f to Color(0xFF05070B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: squad badge + cash + settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val licAccent = profile.licenseStatus.accent
                Surface(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isConfiscated) Color(0xD8290C15) else Color(0xD810141B),
                    border = BorderStroke(1.dp, licAccent.copy(alpha = 0.72f)),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("rash_profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(licAccent)
                        )
                        Text(
                            text = if (isConfiscated) "LIC REVOKED • ACT ${profile.storyChapter}" else "ACT ${profile.storyChapter} • ${profile.licenseStatus.badge}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontSize = 9.5.sp
                            ),
                            color = licAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RashCashPill(formattedCash = fmt.format(state.cash))
                    RashPillIconButton(
                        icon = if (state.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = if (state.musicEnabled) "Mute music" else "Unmute music",
                        onClick = onToggleMusic,
                        tint = if (state.musicEnabled) Color(0xFF62E6FF) else TextSecondary,
                        borderColor = if (state.musicEnabled) Color(0xFF62E6FF).copy(alpha = 0.45f) else Color(0x30FFFFFF),
                        bgColor = Color(0xD810141B),
                        iconSize = 20.dp,
                        tag = "rash_quick_mute_button"
                    )
                    RashPillIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = stringResource(id = R.string.cd_controls_button),
                        onClick = onOpenControls,
                        tint = Color(0xFF62E6FF),
                        borderColor = Color(0xFF62E6FF).copy(alpha = 0.45f),
                        bgColor = Color(0xD810141B),
                        iconSize = 20.dp,
                        tag = "rash_controls_button"
                    )
                    RashPillIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(id = R.string.cd_settings_button),
                        onClick = onOpenSettings,
                        borderColor = RashAmber.copy(alpha = 0.45f),
                        bgColor = Color(0xD810141B),
                        iconSize = 22.dp,
                        tag = "rash_settings_button"
                    )
                }
            }

            // Centerpiece 2D Layered Studio Hero / Superbike Showcase Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0C1017),
                border = BorderStroke(
                    1.3.dp,
                    Brush.linearGradient(
                        listOf(
                            operator.accentColor.copy(alpha = 0.85f),
                            Color(0xFF283344),
                            RashAmberBright.copy(alpha = 0.50f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeBikeStudioStage(
                        bike = bike,
                        operatorAccent = operator.accentColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_3d_stage")
                    )
                    // Top subtle studio rim scrim so upper badges read cleanly over studio glow
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x88070A0F),
                                    1f to Color.Transparent
                                )
                            )
                    )

                    // Top-left operator callsign & tactical codename badge inside showcase
                    Surface(
                        onClick = onOpenGarage,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xCC0D1219),
                        border = BorderStroke(1.dp, operator.accentColor.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .heightIn(min = 48.dp)
                            .testTag("home_operator_badge")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                            Text(
                                text = operator.callsign,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.4.sp
                                ),
                                color = operator.accentColor
                            )
                            Text(
                                text = "${operator.codename} • ${operator.perkSummary}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Top-right equipped bike name & vehicle class badge
                    Surface(
                        onClick = onOpenGarage,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC0D1219),
                        border = BorderStroke(1.dp, bike.accentColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = bike.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = TextPrimary,
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(bike.vehicleClass.badgeColor)
                                )
                                Text(
                                    text = "${bike.vehicleClass.shortLabel} • ${bike.massKg.toInt()}KG",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 8.sp,
                                        letterSpacing = 0.9.sp
                                    ),
                                    color = bike.vehicleClass.badgeColor
                                )
                            }
                        }
                    }

                    // Subtle bottom scrim + title lockup anchored cleanly at the base of the stage
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color(0xE60B0E14)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = stringResource(id = R.string.rash_title),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 30.sp,
                                    letterSpacing = 2.8.sp
                                ),
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(id = R.string.rash_tagline),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = RashAmberBright.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Sleek Tactical Command Console
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xD60B1018),
                border = BorderStroke(
                    1.1.dp,
                    Brush.verticalGradient(
                        listOf(
                            RashAmberBright.copy(alpha = 0.55f),
                            RashAmber.copy(alpha = 0.28f),
                            Color(0x30FFFFFF)
                        )
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Direct-jump Loadout Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onOpenTracks,
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xB8141A24),
                            border = BorderStroke(1.dp, track.accent.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "CIRCUIT • T${track.difficultyTier} • ${track.drivingSideLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.7.sp),
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = track.name,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                        color = track.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = track.accent.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                            }
                        }
                        Surface(
                            onClick = onOpenGarage,
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xB8141A24),
                            border = BorderStroke(1.dp, operator.accentColor.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("SQUAD & BIKE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.7.sp), color = TextSecondary)
                                    Text(
                                        text = "${operator.callsign} • ${bike.name.substringBefore(" ")} • ${state.equippedWeapon.displayName}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = operator.accentColor.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RashStat("TAKEDOWNS", state.totalTakedowns.toString(), RashAmberBright, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(24.dp).background(RashAmber.copy(alpha = 0.25f)))
                        RashStat("TOP SPEED", "${track.displaySpeed(state.topSpeedEver.toFloat())} ${track.speedUnitLabel}", Color(0xFF62E6FF), Modifier.weight(1.1f))
                        Box(Modifier.width(1.dp).height(24.dp).background(RashAmber.copy(alpha = 0.25f)))
                        RashStat("STREAK", "×${state.winStreak}", if (state.winStreak >= 2) Color(0xFF62F5A8) else TextPrimary, Modifier.weight(0.78f))
                    }

                    // Daily Bounty Retention Strip with crisp live progress track
                    val bountyFrac = if (state.dailyBountyTarget > 0) {
                        (state.dailyBountyProgress.toFloat() / state.dailyBountyTarget.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (state.dailyBountyDone) Color(0xCC0D261C) else Color(0xC2141A26),
                        border = BorderStroke(
                            0.9.dp,
                            if (state.dailyBountyDone) Color(0xFF62F5A8).copy(alpha = 0.72f) else RashAmberBright.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("home_daily_bounty")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DAILY • ${state.dailyBountyTitle}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = if (state.dailyBountyDone) Color(0xFF62F5A8) else RashAmberBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (state.dailyBountyDone) "CLAIMED" else "${state.dailyBountyProgress}/${state.dailyBountyTarget} • +$${state.dailyBountyReward}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 9.5.sp
                                    ),
                                    color = if (state.dailyBountyDone) Color(0xFF62F5A8) else Color.White,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x28FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (state.dailyBountyDone) 1f else bountyFrac.coerceAtLeast(0.03f))
                                        .height(3.5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (state.dailyBountyDone) Color(0xFF62F5A8) else RashAmberBright)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenTracks,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("rash_tracks_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF343E4F)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF151921))
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, tint = RashAmberBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(id = R.string.rash_action_tracks),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.5.sp),
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenGarage,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("rash_garage_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF343E4F)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF151921))
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = Color(0xFF62E6FF), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(id = R.string.rash_action_garage),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.5.sp),
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("rash_profile_quick_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, profile.licenseStatus.accent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF151921))
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, tint = profile.licenseStatus.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(id = R.string.rash_action_profile),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.5.sp),
                                color = if (isConfiscated) Color(0xFFFF8FA3) else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    if (state.entryErrorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF311018),
                            border = BorderStroke(1.dp, Color(0xFFFF4D6D)),
                            modifier = Modifier.fillMaxWidth().testTag("home_entry_error_banner")
                        ) {
                            Text(
                                text = state.entryErrorMessage,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                color = Color(0xFFFFB4C0),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    RashPrimaryCta(
                        text = when {
                            isConfiscated && entryFee > 0 -> "ILLEGAL RACE • $${entryFee} CASH"
                            isConfiscated -> "ILLEGAL SCRAP RUN ($0)"
                            else -> stringResource(id = R.string.rash_action_race)
                        },
                        onClick = onRace,
                        trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        fontSizeSp = if (isConfiscated) 16f else 21f,
                        height = 54.dp,
                        modifier = Modifier.fillMaxWidth().testTag("rash_race_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeBikeStudioStage(
    bike: RashBikeSpec,
    operatorAccent: Color,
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
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                0f to Color(0xFF0A1019),
                0.55f to Color(0xFF101826),
                1f to Color(0xFF070A0F)
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        // Parallax studio grid, spotlight halo, turntable rings & ground contact shadow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f + sway * 10f
            val floorY = h * 0.78f

            // Ambient radial studio glow matching bike + operator accents
            drawCircle(
                brush = Brush.radialGradient(
                    0f to bike.accentColor.copy(alpha = 0.30f * glowPulse),
                    0.45f to operatorAccent.copy(alpha = 0.14f * glowPulse),
                    1f to Color.Transparent,
                    center = Offset(cx, h * 0.44f),
                    radius = maxOf(w, h) * 0.62f
                ),
                radius = maxOf(w, h) * 0.62f,
                center = Offset(cx, h * 0.44f)
            )

            // Subtle diagonal speed-line accents in background
            val lineColor = bike.accentColor.copy(alpha = 0.08f)
            for (i in 0 until 6) {
                val yOff = h * (0.14f + i * 0.11f) + sway * (i % 2 * 2 - 1) * 4f
                drawLine(
                    color = lineColor,
                    start = Offset(0f, yOff + 28f),
                    end = Offset(w, yOff - 28f),
                    strokeWidth = 1.5f
                )
            }

            // Perspective studio floor lines
            val gridColor = Color(0x229FB0C4)
            for (step in -3..3) {
                drawLine(
                    color = gridColor,
                    start = Offset(w * 0.5f + step * w * 0.06f, h * 0.58f),
                    end = Offset(w * 0.5f + step * w * 0.24f - sway * 6f, h),
                    strokeWidth = 1.2f
                )
            }

            // Concentric turntable rings on studio floor
            val ringW = w * 0.64f
            val ringH = h * 0.15f
            drawOval(
                color = bike.accentColor.copy(alpha = 0.32f * glowPulse),
                topLeft = Offset(cx - ringW * 0.5f, floorY - ringH * 0.5f),
                size = Size(ringW, ringH),
                style = Stroke(width = 2.2f)
            )
            drawOval(
                color = operatorAccent.copy(alpha = 0.20f),
                topLeft = Offset(cx - ringW * 0.64f, floorY - ringH * 0.66f),
                size = Size(ringW * 1.28f, ringH * 1.32f),
                style = Stroke(width = 1.2f)
            )

            // Soft ground shadow anchored directly beneath the bike tires
            val shW = w * 0.34f
            val shH = h * 0.065f
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xCC000000),
                    0.7f to Color(0x55000000),
                    1f to Color.Transparent,
                    center = Offset(cx, floorY),
                    radius = shW * 0.55f
                ),
                topLeft = Offset(cx - shW * 0.5f, floorY - shH * 0.5f),
                size = Size(shW, shH)
            )
        }

        // Layered bike hero sprite with subtle ambient sway & rim aura
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 34.dp, bottom = 58.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .background(
                        Brush.radialGradient(
                            0f to bike.primaryColor.copy(alpha = 0.30f * glowPulse),
                            0.55f to bike.accentColor.copy(alpha = 0.12f),
                            1f to Color.Transparent
                        )
                    )
            )
            Image(
                painter = painterResource(id = R.drawable.img_char_player_bike),
                contentDescription = "${bike.name} ${bike.vehicleClass.shortLabel} showcase",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.86f)
                    .graphicsLayer {
                        translationX = sway * 8f
                        translationY = sway * sway * -5f
                        rotationZ = sway * 1.8f
                        scaleX = 1f + 0.015f * glowPulse
                        scaleY = 1f + 0.015f * glowPulse
                    }
            )
        }
    }
}

@Composable
private fun RashStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp), color = TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 14.sp),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
