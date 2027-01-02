package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceHighlight
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RashProfileScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onUpdateRiderName: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val profile = state.riderProfile
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val operator = remember(state.selectedOperatorId) {
        RashCatalog.operatorById(state.selectedOperatorId)
    }
    val bike = remember(state.playerBikeId) {
        RashCatalog.bikeById(state.playerBikeId)
    }
    val unlockedTracksCount = remember(state.trackRecords) {
        val counted = state.trackRecords.values.count { it.unlocked }
        if (counted > 0) counted else 1
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showAchievementsDialog by remember { mutableStateOf(false) }
    val unlockedBadgesCount = remember(state.achievements) { state.achievements.count { it.unlocked } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_rash_garage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.18f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to RashVoid.copy(alpha = 0.94f),
                        0.50f to RashSurface.copy(alpha = 0.86f),
                        1f to RashVoid.copy(alpha = 0.98f)
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isLandscapeSplit = maxWidth > maxHeight && maxWidth >= 600.dp
            val isShort = maxHeight < 520.dp
            val hPad = if (isLandscapeSplit) 18.dp else 12.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscapeSplit) 980.dp else 680.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = if (isShort) 6.dp else 10.dp)
            ) {
                // Unified Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (isShort) 6.dp else 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RashPillIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        onClick = onBack,
                        tag = "profile_back_button"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .background(RashMagenta)
                        )
                        Text(
                            text = "DRIVER DOSSIER",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 2.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .background(RashMagenta)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { showAchievementsDialog = true },
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = RashSurfaceElevated,
                            border = BorderStroke(1.dp, RashGold.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_achievements_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Highway achievements and leaderboards",
                                    tint = RashGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$unlockedBadgesCount/${state.achievements.size.coerceAtLeast(16)}",
                                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 12.sp
                                    ),
                                    color = RashGold,
                                    maxLines = 1
                                )
                            }
                        }
                        RashCashPill(formattedCash = fmt.format(state.cash))
                    }
                }

                if (isLandscapeSplit) {
                    // Two-Column Zero-Scroll Landscape Layout: Identity + 2x2 Combat Grid Left | 2x3 Career Bento Right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.86f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RiderIdentityCard(
                                riderName = profile.riderName,
                                callsign = operator.callsign,
                                totalRaces = profile.totalRaces,
                                accentColor = operator.accentColor,
                                bikeName = bike.name,
                                trackName = track.name,
                                compact = isShort,
                                onEditClick = { showRenameDialog = true }
                            )

                            Surface(
                                shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                                color = RashSurfaceGlass,
                                border = BorderStroke(1.dp, RashBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isShort) 8.dp else 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
                                    ) {
                                        MicroStatTile("PODIUMS", "${profile.totalPodiums}", RashGold, Modifier.weight(1f).fillMaxHeight())
                                        MicroStatTile("HITS", "${profile.totalHitsLanded}", RashAmber, Modifier.weight(1f).fillMaxHeight())
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
                                    ) {
                                        MicroStatTile("BUSTED", "${profile.totalArrests}", RashCrimsonSoft, Modifier.weight(1f).fillMaxHeight())
                                        MicroStatTile("WRECKS", "${profile.totalWrecks}", RashCrimsonSoft, Modifier.weight(1f).fillMaxHeight())
                                    }
                                }
                            }
                        }

                        CareerBentoGrid(
                            state = state,
                            trackSpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                            speedUnit = track.speedUnitLabel,
                            unlockedTracksCount = unlockedTracksCount,
                            compact = isShort,
                            includeMicroRow = false,
                            fillHeight = true,
                            modifier = Modifier
                                .weight(1.14f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RiderIdentityCard(
                            riderName = profile.riderName,
                            callsign = operator.callsign,
                            totalRaces = profile.totalRaces,
                            accentColor = operator.accentColor,
                            bikeName = bike.name,
                            trackName = track.name,
                            compact = isShort,
                            onEditClick = { showRenameDialog = true }
                        )

                        CareerBentoGrid(
                            state = state,
                            trackSpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                            speedUnit = track.speedUnitLabel,
                            unlockedTracksCount = unlockedTracksCount,
                            compact = isShort,
                            includeMicroRow = true,
                            fillHeight = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }

        if (showRenameDialog) {
            var draft by remember(profile.riderName) { mutableStateOf(profile.riderName) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        text = "CALLSIGN",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 1.4.sp
                        ),
                        color = RashGold
                    )
                },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 18) draft = it },
                        singleLine = true,
                        label = { Text("Driver Callsign") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RashCyan,
                            unfocusedBorderColor = RashBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = RashMagenta,
                            focusedLabelColor = RashCyan,
                            unfocusedLabelColor = TextMuted
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onUpdateRiderName(draft)
                            showRenameDialog = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("SAVE", color = RashGreen, fontFamily = DisplayFontFamily)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showRenameDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("CANCEL", color = TextSecondary, fontFamily = DisplayFontFamily)
                    }
                }
            )
        }

        if (showAchievementsDialog) {
            val badges = state.achievements.ifEmpty {
                com.satishkumardhule.apexrash.growth.PlayGamesCatalog.evaluateAchievements(
                    com.satishkumardhule.apexrash.growth.PlayerCareerStats(
                        totalWins = profile.totalWins,
                        totalRaces = profile.totalRaces,
                        totalTakedowns = state.totalTakedowns,
                        totalNearMisses = profile.totalNearMisses,
                        bestSpeedMph = state.topSpeedEver
                    )
                )
            }
            AlertDialog(
                onDismissRequest = { showAchievementsDialog = false },
                shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        text = "LEADERBOARDS & BADGES (${badges.count { it.unlocked }}/${badges.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 1.2.sp
                        ),
                        color = RashGold
                    )
                },
                text = {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(com.satishkumardhule.apexrash.growth.HighwayLeaderboard.entries) { lb ->
                            Surface(
                                shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                                color = RashSurface,
                                border = BorderStroke(0.8.dp, RashCyan.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "BOARD • ${lb.title}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                    color = RashCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        items(badges, key = { it.id }) { ach ->
                            Surface(
                                shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                                color = if (ach.unlocked) RashGreen.copy(alpha = 0.14f) else RashSurface,
                                border = BorderStroke(0.8.dp, if (ach.unlocked) RashGreen else RashBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(
                                        text = if (ach.unlocked) "✓ ${ach.title}" else ach.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                        color = if (ach.unlocked) RashGreen else TextPrimary
                                    )
                                    Text(
                                        text = ach.description,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { showAchievementsDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("CLOSE", color = RashCyan, fontFamily = DisplayFontFamily)
                    }
                }
            )
        }
    }
}

@Composable
private fun RiderIdentityCard(
    riderName: String,
    callsign: String,
    totalRaces: Int,
    accentColor: Color,
    bikeName: String,
    trackName: String,
    compact: Boolean = false,
    onEditClick: () -> Unit
) {
    Surface(
        shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
        color = RashSurfaceGlass,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rider_identity_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accentColor.copy(alpha = 0.14f),
                            RashSurface,
                            RashSurfaceElevated
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(RashSurfaceElevated)
                        .border(1.5.dp, accentColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = riderName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 18.sp,
                            letterSpacing = 0.9.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$callsign • $totalRaces RACES",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEditClick)
                        .testTag("profile_edit_name_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit driver callsign",
                        tint = RashCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Active Rig & Circuit summary pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp))
                    .background(RashVoid.copy(alpha = 0.65f))
                    .border(0.9.dp, RashBorder, CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsCar,
                    contentDescription = null,
                    tint = RashCyan,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$bikeName • $trackName",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CareerBentoGrid(
    state: RashUiState,
    trackSpeed: String,
    speedUnit: String,
    unlockedTracksCount: Int,
    compact: Boolean,
    includeMicroRow: Boolean,
    fillHeight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val profile = state.riderProfile
    Surface(
        shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
        color = RashSurfaceGlass,
        border = BorderStroke(1.dp, RashBorder),
        modifier = modifier.testTag("career_stats_grid")
    ) {
        Column(
            modifier = (if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(if (compact) 9.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp)
        ) {
            Row(
                modifier = if (fillHeight) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                BentoStatTile(
                    icon = Icons.Rounded.EmojiEvents,
                    label = "WINS",
                    value = "${profile.totalWins}",
                    accent = RashGreen,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
                BentoStatTile(
                    icon = Icons.Rounded.Whatshot,
                    label = "KOs",
                    value = "${state.totalTakedowns}",
                    accent = RashAmber,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
                BentoStatTile(
                    icon = Icons.Rounded.Speed,
                    label = "TOP $speedUnit",
                    value = trackSpeed,
                    accent = RashCyan,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
            }
            Row(
                modifier = if (fillHeight) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                BentoStatTile(
                    icon = Icons.Rounded.AttachMoney,
                    label = "EARNED",
                    value = compactCashLabel(profile.totalCashEarnedCareer),
                    accent = RashGold,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
                BentoStatTile(
                    icon = Icons.Rounded.FlashOn,
                    label = "STREAK",
                    value = "${state.winStreak}",
                    accent = RashAmber,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
                BentoStatTile(
                    icon = Icons.Rounded.Flag,
                    label = "TRACKS",
                    value = "$unlockedTracksCount/${RashCatalog.tracks.size}",
                    accent = RashCyanSoft,
                    compact = compact,
                    modifier = if (fillHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f)
                )
            }

            if (includeMicroRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MicroStatTag("POD", "${profile.totalPodiums}", RashGold, Modifier.weight(1f))
                    MicroStatTag("HITS", "${profile.totalHitsLanded}", RashAmber, Modifier.weight(1f))
                    MicroStatTag("BUST", "${profile.totalArrests}", RashCrimsonSoft, Modifier.weight(1f))
                    MicroStatTag("WRECK", "${profile.totalWrecks}", RashCrimsonSoft, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = if (compact) 6.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 16.dp else 20.dp)
            )
            Spacer(Modifier.height(if (compact) 3.dp else 5.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(NumericTextStyle).copy(
                    fontSize = if (compact) 19.sp else 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MicroStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(0.9.dp, RashBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(NumericTextStyle).copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.5.sp
                ),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MicroStatTag(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp))
            .background(RashSurfaceHighlight.copy(alpha = 0.72f))
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                fontSize = 10.sp
            ),
            color = accent,
            maxLines = 1
        )
    }
}

private fun compactCashLabel(cash: Int): String = when {
    cash >= 1_000_000 -> String.format(Locale.US, "$%.1fM", cash / 1_000_000f)
    cash >= 10_000 -> String.format(Locale.US, "$%.1fk", cash / 1_000f)
    else -> "$$cash"
}
