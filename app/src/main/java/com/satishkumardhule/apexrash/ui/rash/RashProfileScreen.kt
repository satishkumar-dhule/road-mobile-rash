package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    var showRenameDialog by remember { mutableStateOf(false) }
    var activeLegalInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0A0F18),
                    0.5f to Color(0xFF070A10),
                    1f to Color(0xFF05070B)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    text = "RIDER DOSSIER",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = DisplayFontFamily,
                        letterSpacing = 2.sp,
                        fontSize = 18.sp
                    ),
                    color = Color(0xFFFFCF6E)
                )
                RashCashPill(formattedCash = fmt.format(state.cash))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Official Rider License & Violation Card
                val licAccent = profile.licenseStatus.accent
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0D1420),
                    border = BorderStroke(1.5.dp, licAccent.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_license_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        licAccent.copy(alpha = 0.14f),
                                        Color(0xFF0D1420),
                                        Color(0xFF121824)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(licAccent.copy(alpha = 0.18f))
                                            .border(1.2.dp, licAccent, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) Icons.Rounded.Gavel else Icons.Rounded.Badge,
                                            contentDescription = null,
                                            tint = licAccent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "MOTORSPORT PERMIT • ${profile.licenseNumber}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 9.sp,
                                                letterSpacing = 1.sp
                                            ),
                                            color = TextSecondary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = profile.riderName,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontFamily = DisplayFontFamily,
                                                    letterSpacing = 1.4.sp
                                                ),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { showRenameDialog = true }
                                                    .padding(6.dp)
                                                    .testTag("profile_edit_name_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = "Edit rider callsign",
                                                    tint = Color(0xFF62E6FF),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = rankTitle,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 10.sp
                                            ),
                                            color = Color(0xFFFFCF6E)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = licAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.2.dp, licAccent),
                                    modifier = Modifier
                                        .rotate(if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) -6f else 0f)
                                        .testTag("profile_license_badge")
                                ) {
                                    Text(
                                        text = profile.licenseStatus.badge,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = DisplayFontFamily,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = licAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Penalty Points Gauge
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "VIOLATION POINTS (${profile.licensePoints}/${RashStoryline.CONFISCATE_THRESHOLD})",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.5.sp
                                        ),
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = profile.licenseStatus.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.5.sp
                                        ),
                                        color = licAccent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (profile.licensePoints.toFloat() / RashStoryline.CONFISCATE_THRESHOLD.toFloat()).coerceIn(0f, 1f) },
                                    color = licAccent,
                                    trackColor = Color(0xFF1E2634),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }

                            if (profile.licenseStatus == RashLicenseStatus.CONFISCATED) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF280D14),
                                    border = BorderStroke(1.dp, Color(0xFFFF4D6D).copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "REVOKED TAGS: Street circuits are locked to ILLEGAL UNDERGROUND heats. Pay upfront cash buy-in at the gate (+35% black-market payout) or settle your fine below.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = BodyFontFamily),
                                        color = Color(0xFFFFC8D0),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (reinstateCost > 0) {
                                val canAfford = state.cash >= reinstateCost
                                OutlinedButton(
                                    onClick = onReinstateLicense,
                                    enabled = canAfford,
                                    shape = RoundedCornerShape(13.dp),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (canAfford) Color(0xFF62F5A8) else Color(0x33FFFFFF)
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (canAfford) Color(0xFF102A20) else Color(0xFF141A24),
                                        contentColor = if (canAfford) Color(0xFF62F5A8) else TextSecondary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("reinstate_license_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (profile.licenseStatus == RashLicenseStatus.CONFISCATED)
                                            "REINSTATE LICENSE • $${fmt.format(reinstateCost)} CASH"
                                        else
                                            "EXPUNGE POINTS • $${fmt.format(reinstateCost)} CASH",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = DisplayFontFamily,
                                            letterSpacing = 0.8.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Storyline Progression Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C121D),
                    border = BorderStroke(1.1.dp, chapter.accent.copy(alpha = 0.52f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storyline_chapter_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = chapter.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = chapter.code,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 1.1.sp
                                    ),
                                    color = chapter.accent
                                )
                            }
                            Text(
                                text = chapter.handler,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.2.sp),
                            color = TextPrimary
                        )
                        Text(
                            text = chapter.briefing,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily),
                            color = Color(0xFFCFD8E6)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF131C2B),
                            border = BorderStroke(0.8.dp, chapter.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "OBJECTIVE: ${chapter.objectiveHint}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp
                                ),
                                color = chapter.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        // 5-Act Story Bar
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RashStoryline.chapters.forEach { ch ->
                                val reached = ch.number <= profile.storyChapter
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (reached) chapter.accent else Color(0xFF202A3A))
                                )
                            }
                        }
                    }
                }

                // 3. Career Telemetry Grid
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C121D),
                    border = BorderStroke(1.dp, Color(0xFF273447)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("career_stats_grid")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CAREER TELEMETRY",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 1.4.sp
                            ),
                            color = Color(0xFF62E6FF)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileStatCell("WINS / RACES", "${profile.totalWins} / ${profile.totalRaces}", Color(0xFF62F5A8), Modifier.weight(1f))
                            ProfileStatCell("PODIUMS", "${profile.totalPodiums}", Color(0xFFFFCF6E), Modifier.weight(1f))
                            ProfileStatCell("TOP SPEED", "${track.displaySpeed(state.topSpeedEver.toFloat())} ${track.speedUnitLabel}", Color(0xFF62E6FF), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileStatCell("TAKEDOWNS", "${state.totalTakedowns}", Color(0xFFFF8F2B), Modifier.weight(1f))
                            ProfileStatCell("HITS LANDED", "${profile.totalHitsLanded}", Color(0xFFFFB74D), Modifier.weight(1f))
                            ProfileStatCell("NEAR MISSES", "${profile.totalNearMisses}", Color(0xFF4BE3FF), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileStatCell("ILLEGAL WINS", "${profile.illegalRacesWon} / ${profile.illegalRacesRun}", Color(0xFFFF4D6D), Modifier.weight(1f))
                            ProfileStatCell("BUSTED / WRECK", "${profile.totalArrests} / ${profile.totalWrecks}", Color(0xFFFF6D3B), Modifier.weight(1f))
                            ProfileStatCell("BAIL PAID", "$${fmt.format(profile.totalBailPaid)}", Color(0xFFE9C46A), Modifier.weight(1f))
                        }
                    }
                }

                // 4. Police & Syndicate Activity Rap Sheet
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C121D),
                    border = BorderStroke(1.dp, Color(0xFF273447)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rap_sheet_list")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFFFFB74D), modifier = Modifier.size(18.dp))
                            Text(
                                text = "ACTIVITY & INFRACTION LOG",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.4.sp
                                ),
                                color = Color(0xFFFFB74D)
                            )
                        }
                        HorizontalDivider(color = Color(0xFF1F2937))
                        if (profile.recentActivityLog.isEmpty()) {
                            Text(
                                text = "No street record logged yet. Hit RACE to start your career dossier.",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = BodyFontFamily),
                                color = TextSecondary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            profile.recentActivityLog.forEach { line ->
                                val tagColor = when {
                                    line.contains("BUSTED") || line.contains("CONFISCATED") -> Color(0xFFFF4D6D)
                                    line.contains("REINSTATED") -> Color(0xFF62F5A8)
                                    line.contains("ILLEGAL") -> Color(0xFFFFB74D)
                                    line.contains("WRECKED") -> Color(0xFFFF8F2B)
                                    else -> Color(0xFF62E6FF)
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF121A26),
                                    border = BorderStroke(0.8.dp, tagColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.5.sp
                                        ),
                                        color = tagColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. About & Legal (local placeholders; no external intents)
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

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C121D),
                    border = BorderStroke(1.dp, Color(0xFF273447)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("about_legal_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = Color(0xFF62E6FF),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.about_legal_title).uppercase(Locale.US),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.4.sp
                                ),
                                color = Color(0xFF62E6FF)
                            )
                        }
                        HorizontalDivider(color = Color(0xFF1F2937))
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
                }

                Spacer(Modifier.height(12.dp))
            }
        }

        if (showRenameDialog) {
            var draft by remember(profile.riderName) { mutableStateOf(profile.riderName) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                containerColor = Color(0xFF121926),
                title = {
                    Text(
                        "UPDATE CALLSIGN",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = Color(0xFFFFCF6E)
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
                        Text("SAVE", color = Color(0xFF62F5A8), fontFamily = DisplayFontFamily)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("CANCEL", color = TextSecondary)
                    }
                }
            )
        }

        activeLegalInfo?.let { (dialogTitle, dialogBody) ->
            AlertDialog(
                onDismissRequest = { activeLegalInfo = null },
                containerColor = Color(0xFF121926),
                title = {
                    Text(
                        text = dialogTitle.uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                        color = Color(0xFF62E6FF)
                    )
                },
                text = {
                    Text(
                        text = dialogBody,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily),
                        color = Color(0xFFCFD8E6)
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeLegalInfo = null }) {
                        Text("CLOSE", color = Color(0xFF62F5A8), fontFamily = DisplayFontFamily)
                    }
                }
            )
        }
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
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF111926),
        border = BorderStroke(0.8.dp, Color(0xFF233044)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF9FB0C7),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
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
                    fontSize = 9.sp,
                    letterSpacing = 0.6.sp
                ),
                color = if (onClick != null) Color(0xFFFFCF6E) else Color(0xFF62E6FF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF111926),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
