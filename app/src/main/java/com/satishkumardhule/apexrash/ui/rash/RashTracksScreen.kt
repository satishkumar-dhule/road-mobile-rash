package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashStoryline
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary

private val WORLD_REGIONS = listOf("ALL", "USA", "INDIA", "EUROPE", "ASIA", "S.AMER", "AFRICA", "OCEANIA")

@Composable
fun RashTracksScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onSelectTrack: (Int) -> Unit
) {
    BackHandler(onBack = onBack)

    var showMapMode by remember { mutableStateOf(true) }
    var activeRegion by remember { mutableStateOf("ALL") }
    var previewIndex by remember(state.selectedTrackIndex) { mutableIntStateOf(state.selectedTrackIndex) }

    val filteredTracks = remember(activeRegion) {
        if (activeRegion == "ALL") RashCatalog.tracks
        else RashCatalog.tracks.filter { it.worldRegion == activeRegion }
    }
    val previewTrack = remember(previewIndex) {
        RashCatalog.tracks.getOrElse(previewIndex) { RashCatalog.tracks.first() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF070A10))) {
        Image(
            painter = painterResource(id = R.drawable.img_rash_garage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xEA070B12),
                        0.6f to Color(0xDC080D16),
                        1f to Color(0xF605070B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Top Header with Map / List toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RashPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back),
                    onClick = onBack,
                    tag = "tracks_back_button"
                )
                Text(
                    text = "WORLD CIRCUIT (${RashCatalog.tracks.size})",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.8.sp, fontSize = 18.sp),
                    color = Color(0xFFFFCF6E)
                )
                RashPillIconButton(
                    icon = if (showMapMode) Icons.Rounded.ViewList else Icons.Rounded.Map,
                    contentDescription = if (showMapMode) "Switch to list view" else "Switch to world map",
                    onClick = { showMapMode = !showMapMode },
                    tint = Color(0xFFFFCF6E),
                    borderColor = Color(0x66FFCF6E),
                    tag = "tracks_view_toggle"
                )
            }

            if (state.riderProfile.licenseStatus == RashLicenseStatus.CONFISCATED || state.entryErrorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xE02A0C16),
                    border = BorderStroke(1.dp, Color(0xFFFF4D6D).copy(alpha = 0.78f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .testTag("tracks_illegal_banner")
                ) {
                    Text(
                        text = state.entryErrorMessage
                            ?: "LICENSE CONFISCATED • ILLEGAL CASH BUY-IN REQUIRED (+35% BLACK-MARKET PAYOUT)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                        color = Color(0xFFFFB4C0),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 2
                    )
                }
            }

            // World Region Filter Bar (works smoothly in both Map & List views!)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(WORLD_REGIONS, key = { it }) { region ->
                    val sel = region == activeRegion
                    val count = if (region == "ALL") RashCatalog.tracks.size else RashCatalog.tracks.count { it.worldRegion == region }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (sel) Color(0xFFFFCF6E) else Color(0xAA0C1320),
                        border = BorderStroke(1.dp, if (sel) Color(0xFFFFCF6E) else Color(0x33FFFFFF)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                activeRegion = region
                                val first = if (region == "ALL") RashCatalog.tracks.firstOrNull() else RashCatalog.tracks.firstOrNull { it.worldRegion == region }
                                if (first != null) previewIndex = first.index
                            }
                            .testTag("region_chip_${region.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 13.dp)) {
                            Text(
                                text = "$region ($count)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp, letterSpacing = 0.8.sp),
                                color = if (sel) Color(0xFF0A0D12) else TextPrimary
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = showMapMode,
                label = "trackViewMode",
                modifier = Modifier.fillMaxSize()
            ) { isMap ->
                if (isMap) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                            .padding(top = 6.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RashWorldMapPanel(
                            allTracks = RashCatalog.tracks,
                            visibleTracks = filteredTracks,
                            trackRecords = state.trackRecords,
                            selectedTrackIndex = previewIndex,
                            activeRegion = activeRegion,
                            onPreviewTrack = { idx -> previewIndex = idx },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        // Scrollable track chip selector across the filtered region
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredTracks, key = { it.index }) { t ->
                                val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = t.index == 0)
                                val sel = t.index == previewIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) t.accent.copy(alpha = 0.28f) else Color(0xAA0C1320),
                                    border = BorderStroke(if (sel) 1.5.dp else 0.8.dp, if (sel) t.accent else Color(0x33FFFFFF)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { previewIndex = t.index }
                                        .testTag("track_chip_${t.index + 1}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 11.dp)
                                    ) {
                                        Text(
                                            text = if (rec.unlocked) "${t.index + 1}" else "L${t.index + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                            color = if (sel) Color.White else if (rec.unlocked) t.accent else TextSecondary
                                        )
                                        Text(
                                            text = t.country.take(3),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = previewTrack,
                            label = "dossierTransition"
                        ) { t ->
                            val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = t.index == 0)
                            val entryFee = RashStoryline.entryFeeCash(t, state.riderProfile.licenseStatus, state.cash)
                            val isIllegal = state.riderProfile.licenseStatus == RashLicenseStatus.CONFISCATED
                            SelectedTrackDossier(
                                track = t,
                                record = rec,
                                isIllegal = isIllegal,
                                entryFee = entryFee,
                                canAfford = state.cash >= entryFee,
                                onRace = { onSelectTrack(t.index) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredTracks, key = { it.index }) { track ->
                            val record = state.trackRecords[track.index] ?: TrackRecord(unlocked = track.index == 0)
                            val entryFee = RashStoryline.entryFeeCash(track, state.riderProfile.licenseStatus, state.cash)
                            TrackCard(
                                track = track,
                                record = record,
                                isSelected = state.selectedTrackIndex == track.index,
                                isIllegal = state.riderProfile.licenseStatus == RashLicenseStatus.CONFISCATED,
                                entryFee = entryFee,
                                onClick = { if (record.unlocked) onSelectTrack(track.index) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedTrackDossier(
    track: RashTrack,
    record: TrackRecord,
    isIllegal: Boolean,
    entryFee: Int,
    canAfford: Boolean,
    onRace: () -> Unit
) {
    val skyRes = skyResForTrack(track)
    val distLabel = track.displayDistanceLabel()
    val forks = remember(track.index) { RashCatalog.buildForks(track) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xEE0B111C),
        border = BorderStroke(1.2.dp, track.accent.copy(alpha = if (record.unlocked) 0.72f else 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().alpha(if (record.unlocked) 0.30f else 0.14f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(0f to Color(0xD80A101A), 1f to Color(0xF2080C14)))
            )

            Column(
                modifier = Modifier.fillMaxWidth().padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        val isBoss = RashCatalog.isBossTrack(track.index)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${track.country} • ${track.regionLabel} • TIER ${track.difficultyTier}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.sp,
                                    fontSize = 9.5.sp
                                ),
                                color = track.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isBoss) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF3E1806),
                                    border = BorderStroke(0.9.dp, Color(0xFFFFD166))
                                ) {
                                    Text(
                                        text = "BOSS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp, letterSpacing = 0.9.sp),
                                        color = Color(0xFFFFD166),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily, fontSize = 17.sp),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xB8090E17),
                        border = BorderStroke(0.8.dp, difficultyColor(track.difficultyTier).copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = track.surfaceLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (track.isLeftHandTraffic) Color(0xCC132B36) else Color(0xCC2A1F10),
                        border = BorderStroke(
                            0.9.dp,
                            if (track.isLeftHandTraffic) Color(0xFF62E6FF).copy(alpha = 0.8f) else Color(0xFFFFD166).copy(alpha = 0.8f)
                        )
                    ) {
                        Text(
                            text = "${track.drivingSideLabel} • ${track.speedUnitLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                            color = if (track.isLeftHandTraffic) Color(0xFF62E6FF) else Color(0xFFFFD166),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    track.traits.forEach { trait ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC0A0F18),
                            border = BorderStroke(0.9.dp, trait.accent.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = trait.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                                color = trait.accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                TrackRouteGraph(
                    forks = forks,
                    trackLengthMeters = track.lengthMeters,
                    trackAccent = track.accent,
                    routeCombos = track.routeComboCount
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStatBar("RAGE", (track.roadRageLevel / 1.5f).coerceIn(0.15f, 1f), Color(0xFFFF595E), Modifier.weight(1f))
                    MiniStatBar("DIRT", track.dirtAmount.coerceIn(0.05f, 1f), Color(0xFFE9C46A), Modifier.weight(1f))
                    MiniStatBar("GRIP", track.gripMult.coerceIn(0.4f, 1f), Color(0xFF62F5A8), Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(distLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("PRIZE $${RashCatalog.effectivePrize(track)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF62F5A8))
                            if (isIllegal) {
                                Text(
                                    text = if (entryFee > 0) "BUY-IN $$entryFee" else "SCRAP $0",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                    color = if (canAfford) Color(0xFFFF8F2B) else Color(0xFFFF4D6D)
                                )
                            }
                        }
                        if (record.bestPlace > 0) {
                            val timeStr = if (record.bestTimeSec > 0f) " • ${String.format(java.util.Locale.US, "%.1fs", record.bestTimeSec)}" else ""
                            Text("BEST ${placeLabel(record.bestPlace)}$timeStr", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCF6E))
                        } else if (!record.unlocked) {
                            Text("Finish previous track top-3 to unlock", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }

                    RashPrimaryCta(
                        text = when {
                            !record.unlocked -> "LOCKED"
                            isIllegal && entryFee > 0 -> "ILLEGAL • $$entryFee"
                            isIllegal -> "ILLEGAL $0"
                            else -> "RACE"
                        },
                        onClick = onRace,
                        enabled = record.unlocked,
                        leadingIcon = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        height = 48.dp,
                        fontSizeSp = if (isIllegal) 11.5f else 13f,
                        modifier = Modifier.testTag("map_race_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStatBar(
    label: String,
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp, letterSpacing = 0.6.sp),
            color = TextSecondary
        )
        LinearProgressIndicator(
            progress = { value },
            color = color,
            trackColor = Color(0x33FFFFFF),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun TrackCard(
    track: RashTrack,
    record: TrackRecord,
    isSelected: Boolean,
    isIllegal: Boolean = false,
    entryFee: Int = 0,
    onClick: () -> Unit
) {
    val skyRes = skyResForTrack(track)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (record.unlocked) Color(0xCC0D131D) else Color(0x990A0D12),
        border = BorderStroke(
            if (isSelected) 1.6.dp else 1.dp,
            if (record.unlocked) track.accent.copy(alpha = if (isSelected) 0.95f else 0.45f) else Color(0x30FFFFFF)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = record.unlocked, onClick = onClick)
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .alpha(if (record.unlocked) 1f else 0.52f)
        ) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().alpha(if (record.unlocked) 0.45f else 0.20f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.horizontalGradient(0f to Color(0xEC090D14), 0.6f to Color(0xC80B1018), 1f to Color(0x880B1018)))
            )

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(track.biome.skyHorizon, track.accent)))
                )
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${track.country} • T${track.difficultyTier}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                            color = difficultyColor(track.difficultyTier)
                        )
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily, fontSize = 14.sp),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = track.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = BodyFontFamily),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val distLabel = track.displayDistanceLabel()
                        Text(distLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            track.drivingSideLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                            color = if (track.isLeftHandTraffic) Color(0xFF62E6FF) else Color(0xFFFFD166)
                        )
                        Text(
                            "${track.forkCount}× FORK",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                            color = track.accent
                        )
                        Text("$${RashCatalog.effectivePrize(track)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF62F5A8))
                        if (isIllegal) {
                            Text(
                                text = if (entryFee > 0) "ILLEGAL $$entryFee" else "SCRAP $0",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = Color(0xFFFF4D6D)
                            )
                        }
                        if (RashCatalog.isBossTrack(track.index)) {
                            Text("BOSS", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily), color = Color(0xFFFFD166))
                        }
                        if (record.bestPlace > 0) {
                            Text("BEST ${placeLabel(record.bestPlace)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCF6E))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (record.unlocked) track.accent.copy(alpha = 0.28f) else Color(0xFF1A1F28)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        contentDescription = if (record.unlocked) "Race track" else "Locked",
                        tint = if (record.unlocked) track.accent else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun difficultyColor(tier: Int): Color = when (tier) {
    1 -> Color(0xFF62F5A8)
    2 -> Color(0xFF62E6FF)
    3 -> Color(0xFFFFCF6E)
    4 -> Color(0xFFFF8F2B)
    else -> Color(0xFFFF4D6D)
}

private fun placeLabel(place: Int): String = when (place) {
    1 -> "1ST"
    2 -> "2ND"
    3 -> "3RD"
    else -> "${place}TH"
}

@Composable
private fun TrackRouteGraph(
    forks: List<RouteForkZone>,
    trackLengthMeters: Float,
    trackAccent: Color,
    routeCombos: Int
) {
    val shortcutTags = remember(forks) {
        forks.joinToString(" • ") { f ->
            val shorter = if (f.left.lengthFactor <= f.right.lengthFactor) f.left else f.right
            shorter.archetype.shortTag
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xB8080D15),
        border = BorderStroke(0.9.dp, trackAccent.copy(alpha = 0.36f)),
        modifier = Modifier.fillMaxWidth().testTag("track_route_graph")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MULTI-PATH GRAPH • $shortcutTags",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.sp,
                        letterSpacing = 0.7.sp
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${forks.size} FORKS • $routeCombos ROUTES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = trackAccent,
                    maxLines = 1
                )
            }

            Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val cy = size.height * 0.5f
                val spreadY = size.height * 0.36f
                val totalM = trackLengthMeters.coerceAtLeast(1f)

                // Main spine connecting Start -> Finish
                drawLine(
                    color = Color(0x4594A3B8),
                    start = Offset(padX, cy),
                    end = Offset(size.width - padX, cy),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val branchPath = Path()
                for (fork in forks) {
                    val sx = padX + (fork.startZ / totalM).coerceIn(0.02f, 0.94f) * usableW
                    val cx = padX + (fork.commitZ / totalM).coerceIn(0.03f, 0.95f) * usableW
                    val ex = padX + (fork.endZ / totalM).coerceIn(0.06f, 0.98f) * usableW
                    val midX = (cx + ex) * 0.5f

                    val leftIsShortcut = fork.left.lengthFactor < 0.96f
                    val rightIsShortcut = fork.right.lengthFactor < 0.96f

                    // Upper arc = LEFT corridor
                    branchPath.reset()
                    branchPath.moveTo(sx, cy)
                    branchPath.cubicTo(
                        cx, cy - spreadY * 0.8f,
                        midX - (ex - cx) * 0.22f, cy - spreadY,
                        midX, cy - spreadY
                    )
                    branchPath.cubicTo(
                        midX + (ex - cx) * 0.22f, cy - spreadY,
                        ex - (ex - cx) * 0.08f, cy - spreadY * 0.65f,
                        ex, cy
                    )
                    drawPath(
                        path = branchPath,
                        color = fork.left.archetype.accent.copy(alpha = if (leftIsShortcut) 0.95f else 0.72f),
                        style = Stroke(width = (if (leftIsShortcut) 2.2f else 1.5f).dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Lower arc = RIGHT corridor
                    branchPath.reset()
                    branchPath.moveTo(sx, cy)
                    branchPath.cubicTo(
                        cx, cy + spreadY * 0.8f,
                        midX - (ex - cx) * 0.22f, cy + spreadY,
                        midX, cy + spreadY
                    )
                    branchPath.cubicTo(
                        midX + (ex - cx) * 0.22f, cy + spreadY,
                        ex - (ex - cx) * 0.08f, cy + spreadY * 0.65f,
                        ex, cy
                    )
                    drawPath(
                        path = branchPath,
                        color = fork.right.archetype.accent.copy(alpha = if (rightIsShortcut) 0.95f else 0.72f),
                        style = Stroke(width = (if (rightIsShortcut) 2.2f else 1.5f).dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Split & converge nodes
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = Offset(sx, cy))
                    drawCircle(color = trackAccent, radius = 2.2.dp.toPx(), center = Offset(ex, cy))
                }

                // Start & shared Finish markers
                drawCircle(color = Color(0xFF62F5A8), radius = 3.6.dp.toPx(), center = Offset(padX, cy))
                drawCircle(color = Color(0xFFFFCF6E), radius = 4.2.dp.toPx(), center = Offset(size.width - padX, cy))
                drawCircle(color = Color(0xFF0A0F18), radius = 1.8.dp.toPx(), center = Offset(size.width - padX, cy))
            }
        }
    }
}
