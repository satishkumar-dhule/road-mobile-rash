package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.BuildConfig
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashStoryline
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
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
    onReinstateLicense: () -> Unit,
    onUpdateRiderName: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val profile = state.riderProfile
    val chapter = remember(profile.storyChapter) { RashStoryline.chapterByNumber(profile.storyChapter) }
    val rankTitle = remember(profile, state.totalTakedowns) {
        RashStoryline.riderRankTitle(profile, state.totalTakedowns)
    }
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val reinstateCost = remember(profile.licensePoints, profile.licenseStatus) {
        RashStoryline.reinstateFeeCash(profile.licensePoints, profile.licenseStatus)
    }
    val unlockedTracksCount = remember(state.trackRecords) {
        val counted = state.trackRecords.values.count { it.unlocked }
        if (counted > 0) counted else 1
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showBriefingDialog by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }
    var showAllLogs by remember { mutableStateOf(false) }
    var activeLegalInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    val statusTone = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> RashTone.EMERALD
        RashLicenseStatus.PROBATION -> RashTone.GOLD
        RashLicenseStatus.CONFISCATED -> RashTone.DANGER
    }
    val statusAccent = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> RashGreen
        RashLicenseStatus.PROBATION -> RashGold
        RashLicenseStatus.CONFISCATED -> RashCrimson
    }
    val statusTextColor = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> RashGreen
        RashLicenseStatus.PROBATION -> RashGold
        RashLicenseStatus.CONFISCATED -> RashCrimsonSoft
    }
    val statusSurface = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> RashGreenSurface
        RashLicenseStatus.PROBATION -> RashGoldSurface
        RashLicenseStatus.CONFISCATED -> RashDangerSurface
    }
    val statusLabel = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> "VALID"
        RashLicenseStatus.PROBATION -> "WARN"
        RashLicenseStatus.CONFISCATED -> "REVOKED"
    }
    val statusIcon = when (profile.licenseStatus) {
        RashLicenseStatus.VALID -> Icons.Rounded.CheckCircle
        RashLicenseStatus.PROBATION -> Icons.Rounded.Warning
        RashLicenseStatus.CONFISCATED -> Icons.Rounded.Gavel
    }

    val privacyTitle = stringResource(id = R.string.about_privacy_policy)
    val privacyBody = stringResource(id = R.string.about_privacy_body)
    val termsTitle = stringResource(id = R.string.about_terms_of_service)
    val termsBody = stringResource(id = R.string.about_terms_body)
    val supportTitle = stringResource(id = R.string.about_support)
    val supportEmail = stringResource(id = R.string.about_support_email)
    val supportBody = stringResource(id = R.string.about_support_body)
    val ossTitle = stringResource(id = R.string.about_oss_licenses)
    val ossBody = stringResource(id = R.string.about_oss_body)
    val versionLabel = stringResource(id = R.string.about_app_version)
    val versionValue = stringResource(
        id = R.string.about_version_format,
        BuildConfig.VERSION_NAME,
        BuildConfig.VERSION_CODE
    )
    val placeholderBadge = stringResource(id = R.string.about_placeholder_badge)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0A1024),
                    0.5f to RashVoid,
                    1f to Color(0xFF03040A)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Compact Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RashPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back),
                    onClick = onBack,
                    tag = "profile_back_button"
                )
                Text(
                    text = "RIDER",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = DisplayFontFamily,
                        letterSpacing = 1.8.sp,
                        fontSize = 17.sp
                    ),
                    color = RashCyan,
                    maxLines = 1
                )
                RashCashPill(formattedCash = fmt.format(state.cash))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Compact Horizontal Hero Rider Card + Emotional License Status + Heat Pips
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RashSurface,
                    border = BorderStroke(1.3.dp, statusAccent.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_license_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        statusAccent.copy(alpha = 0.14f),
                                        RashSurface,
                                        RashSurfaceElevated
                                    )
                                )
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Helmet / rider emblem
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(statusSurface)
                                    .border(1.5.dp, statusAccent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) {
                                        Icons.Rounded.Gavel
                                    } else {
                                        Icons.Rounded.Badge
                                    },
                                    contentDescription = null,
                                    tint = statusTextColor,
                                    modifier = Modifier.size(23.dp)
                                )
                            }

                            // Callsign + rank + permit ID
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = profile.riderName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 16.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { showRenameDialog = true }
                                            .testTag("profile_edit_name_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit rider callsign",
                                            tint = RashCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$rankTitle • ${profile.licenseNumber}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp
                                    ),
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Emotional status badge (isolated graphicsLayer pulse only when confiscated)
                            LicenseStatusBadge(
                                label = statusLabel,
                                icon = statusIcon,
                                accentColor = statusAccent,
                                textColor = statusTextColor,
                                surfaceColor = statusSurface,
                                pulse = profile.licenseStatus == RashLicenseStatus.CONFISCATED
                            )
                        }

                        // Compact 12-pip heat/penalty bar (replaces verbose gauge copy)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Whatshot,
                                contentDescription = "Violation points",
                                tint = statusTextColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for (i in 1..RashStoryline.CONFISCATE_THRESHOLD) {
                                    val lit = i <= profile.licensePoints
                                    val pipColor = when {
                                        !lit -> Color(0xFF1F2B3E)
                                        i >= RashStoryline.CONFISCATE_THRESHOLD - 2 -> RashCrimson
                                        i >= RashStoryline.PROBATION_THRESHOLD -> RashGold
                                        else -> RashGreen
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(pipColor)
                                    )
                                }
                            }
                            Text(
                                text = "${profile.licensePoints}/${RashStoryline.CONFISCATE_THRESHOLD}",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 11.sp
                                ),
                                color = statusTextColor,
                                maxLines = 1
                            )
                        }

                        if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) {
                            EmotionBannerPill(
                                text = "ILLEGAL ONLY • +35% PAYOUT",
                                icon = Icons.Rounded.Gavel,
                                tone = statusTone,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (reinstateCost > 0) {
                            val canAfford = state.cash >= reinstateCost
                            StickyPrimaryCta(
                                text = if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) {
                                    "REINSTATE • $${fmt.format(reinstateCost)}"
                                } else {
                                    "CLEAR PTS • $${fmt.format(reinstateCost)}"
                                },
                                onClick = onReinstateLicense,
                                tone = RashTone.EMERALD,
                                enabled = canAfford,
                                leadingIcon = Icons.Rounded.VerifiedUser,
                                height = 48.dp,
                                tag = "reinstate_license_button",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 2. 3-Column Bento Stat Grid (big bold tabular numbers + icon + 1-word label)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RashSurface,
                    border = BorderStroke(1.dp, RashBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("career_stats_grid")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            BentoStatTile(
                                icon = Icons.Rounded.EmojiEvents,
                                label = "WINS",
                                value = "${profile.totalWins}",
                                accent = RashGreen,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.Whatshot,
                                label = "KOs",
                                value = "${state.totalTakedowns}",
                                accent = RashAmber,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.Speed,
                                label = "TOP ${track.speedUnitLabel}",
                                value = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                                accent = RashCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            BentoStatTile(
                                icon = Icons.Rounded.AttachMoney,
                                label = "CASH",
                                value = compactCashLabel(state.cash),
                                accent = RashGold,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.FlashOn,
                                label = "STREAK",
                                value = "${state.winStreak}",
                                accent = RashAmber,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.Flag,
                                label = "TRACKS",
                                value = "$unlockedTracksCount/${RashCatalog.tracks.size}",
                                accent = RashCyanSoft,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Compact secondary telemetry strip (zero prose, every career metric kept!)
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

                // 3. Compact Storyline Strip (tap for full handler briefing dialog)
                Surface(
                    onClick = { showBriefingDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = RashSurface,
                    border = BorderStroke(1.dp, chapter.accent.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storyline_chapter_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = chapter.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ACT ${profile.storyChapter}",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                color = chapter.accent,
                                maxLines = 1
                            )
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "View briefing",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            RashStoryline.chapters.forEach { ch ->
                                val reached = ch.number <= profile.storyChapter
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(if (reached) chapter.accent else Color(0xFF1F2B3E))
                                )
                            }
                        }
                        Text(
                            text = chapter.objectiveHint,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4. Compact Activity Rap Sheet (top 3 entries with expand toggle)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RashSurface,
                    border = BorderStroke(1.dp, RashBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rap_sheet_list")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = RashAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "LOG",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 1.sp,
                                        fontSize = 12.sp
                                    ),
                                    color = RashAmber,
                                    maxLines = 1
                                )
                            }
                            if (profile.recentActivityLog.size > 2) {
                                Text(
                                    text = if (showAllLogs) "LESS" else "ALL (${profile.recentActivityLog.size})",
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                        fontSize = 11.sp
                                    ),
                                    color = RashCyan,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showAllLogs = !showAllLogs }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (profile.recentActivityLog.isEmpty()) {
                            Text(
                                text = "No events yet",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp
                                ),
                                color = TextMuted,
                                maxLines = 1
                            )
                        } else {
                            val entries = if (showAllLogs) {
                                profile.recentActivityLog.take(4)
                            } else {
                                profile.recentActivityLog.take(2)
                            }
                            entries.forEach { line ->
                                val tagColor = when {
                                    line.contains("BUSTED") || line.contains("CONFISCATED") -> RashCrimsonSoft
                                    line.contains("REINSTATED") -> RashGreen
                                    line.contains("ILLEGAL") -> RashGold
                                    line.contains("WRECKED") -> RashAmber
                                    else -> RashCyanSoft
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RashSurfaceElevated)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(tagColor)
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp
                                        ),
                                        color = tagColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Compact Action Row: Rename | Briefing | Legal (opens inline AlertDialog)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionIconBadge(
                        icon = Icons.Rounded.Edit,
                        label = "NAME",
                        onClick = { showRenameDialog = true },
                        accentColor = RashCyan,
                        modifier = Modifier.weight(1f)
                    )
                    ActionIconBadge(
                        icon = Icons.Rounded.MenuBook,
                        label = "STORY",
                        onClick = { showBriefingDialog = true },
                        accentColor = chapter.accent,
                        modifier = Modifier.weight(1f)
                    )
                    ActionIconBadge(
                        icon = Icons.Rounded.Info,
                        label = "LEGAL",
                        onClick = { showLegalDialog = true },
                        accentColor = RashGold,
                        tag = "about_legal_card",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = versionValue,
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 11.sp
                    ),
                    color = TextMuted,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 2.dp)
                )
            }
        }

        if (showRenameDialog) {
            var draft by remember(profile.riderName) { mutableStateOf(profile.riderName) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        "CALLSIGN",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = RashGold
                    )
                },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 18) draft = it },
                        singleLine = true,
                        label = { Text("Rider Name") }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onUpdateRiderName(draft)
                            showRenameDialog = false
                        }
                    ) {
                        Text("SAVE", color = RashGreen, fontFamily = DisplayFontFamily)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("CANCEL", color = TextSecondary)
                    }
                }
            )
        }

        if (showBriefingDialog) {
            AlertDialog(
                onDismissRequest = { showBriefingDialog = false },
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        text = "${chapter.code} • ${chapter.title}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = chapter.accent
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = chapter.handler,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                            color = TextMuted
                        )
                        Text(
                            text = chapter.briefing,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily),
                            color = TextSecondary
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = RashSurfaceHighlight,
                            border = BorderStroke(0.8.dp, chapter.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = chapter.objectiveHint,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = chapter.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBriefingDialog = false }) {
                        Text("CLOSE", color = RashGreen, fontFamily = DisplayFontFamily)
                    }
                }
            )
        }

        if (showLegalDialog) {
            AlertDialog(
                onDismissRequest = { showLegalDialog = false },
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        text = stringResource(id = R.string.about_legal_title).uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = RashCyan
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AboutLegalRow(
                            icon = Icons.Rounded.Policy,
                            label = privacyTitle,
                            value = placeholderBadge,
                            tag = "about_row_privacy",
                            onClick = { activeLegalInfo = privacyTitle to privacyBody }
                        )
                        AboutLegalRow(
                            icon = Icons.Rounded.Description,
                            label = termsTitle,
                            value = placeholderBadge,
                            tag = "about_row_terms",
                            onClick = { activeLegalInfo = termsTitle to termsBody }
                        )
                        AboutLegalRow(
                            icon = Icons.Rounded.Email,
                            label = supportTitle,
                            value = supportEmail,
                            tag = "about_row_support",
                            onClick = { activeLegalInfo = supportTitle to supportBody }
                        )
                        AboutLegalRow(
                            icon = Icons.Rounded.Code,
                            label = ossTitle,
                            value = placeholderBadge,
                            tag = "about_row_licenses",
                            onClick = { activeLegalInfo = ossTitle to ossBody }
                        )
                        AboutLegalRow(
                            icon = Icons.Rounded.Info,
                            label = versionLabel,
                            value = versionValue,
                            tag = "about_row_version",
                            onClick = null
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLegalDialog = false }) {
                        Text("CLOSE", color = RashGreen, fontFamily = DisplayFontFamily)
                    }
                }
            )
        }

        activeLegalInfo?.let { (dialogTitle, dialogBody) ->
            AlertDialog(
                onDismissRequest = { activeLegalInfo = null },
                containerColor = RashSurfaceElevated,
                title = {
                    Text(
                        text = dialogTitle.uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = RashCyan
                    )
                },
                text = {
                    Text(
                        text = dialogBody,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily),
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeLegalInfo = null }) {
                        Text("CLOSE", color = RashGreen, fontFamily = DisplayFontFamily)
                    }
                }
            )
        }
    }
}

@Composable
private fun BentoStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(NumericTextStyle).copy(
                    fontSize = 16.sp,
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
                    letterSpacing = 0.5.sp
                ),
                color = accent,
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
            .clip(RoundedCornerShape(8.dp))
            .background(RashSurfaceHighlight.copy(alpha = 0.65f))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = TextMuted,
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

@Composable
private fun AboutLegalRow(
    icon: ImageVector,
    label: String,
    value: String,
    tag: String,
    onClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = RashSurface,
        border = BorderStroke(0.8.dp, RashBorder),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp
                ),
                color = if (onClick != null) RashGold else RashCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun LicenseStatusBadge(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    textColor: Color,
    surfaceColor: Color,
    pulse: Boolean
) {
    val pulseModifier = if (pulse) {
        val transition = rememberInfiniteTransition(label = "licensePulse")
        val alphaState = transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820),
                repeatMode = RepeatMode.Reverse
            ),
            label = "badgePulseVal"
        )
        Modifier.graphicsLayer { alpha = alphaState.value }
    } else {
        Modifier
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = surfaceColor,
        border = BorderStroke(1.2.dp, accentColor),
        modifier = pulseModifier.testTag("profile_license_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

private fun compactCashLabel(cash: Int): String = when {
    cash >= 1_000_000 -> String.format(Locale.US, "$%.1fM", cash / 1_000_000f)
    cash >= 10_000 -> String.format(Locale.US, "$%.1fk", cash / 1_000f)
    else -> "$$cash"
}
