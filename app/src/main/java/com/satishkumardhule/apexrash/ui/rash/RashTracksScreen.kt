package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale

private val WORLD_REGIONS = listOf("ALL", "USA", "INDIA", "EUROPE", "ASIA", "S.AMER", "AFRICA", "OCEANIA")

@Composable
fun RashTracksScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onSelectDifficulty: (RashDifficulty) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var showMapMode by remember { mutableStateOf(true) }
    var activeRegion by remember { mutableStateOf("ALL") }
    var previewIndex by remember(state.selectedTrackIndex) { mutableIntStateOf(state.selectedTrackIndex) }
    var lockedHintIndex by remember { mutableIntStateOf(-1) }
    var listPage by remember(activeRegion) { mutableIntStateOf(0) }

    val filteredTracks = remember(activeRegion) {
        if (activeRegion == "ALL") RashCatalog.tracks
        else RashCatalog.tracks.filter { it.worldRegion == activeRegion }
    }
    val previewTrack = remember(previewIndex) {
        RashCatalog.tracks.getOrElse(previewIndex) { RashCatalog.tracks.first() }
    }

    Box(modifier = Modifier.fillMaxSize().background(RashVoid)) {
        Image(
            painter = painterResource(id = R.drawable.img_rash_garage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.24f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to RashVoid.copy(alpha = 0.96f),
                        0.55f to RashSurface.copy(alpha = 0.89f),
                        1f to RashVoid.copy(alpha = 0.99f)
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isLandscapeSplit = maxWidth > maxHeight && maxWidth >= 600.dp
            val isNarrowHeader = maxWidth < 390.dp
            val isCompactLayout = maxHeight < 520.dp || isNarrowHeader
            val hPad = if (isLandscapeSplit) 18.dp else if (isNarrowHeader) 8.dp else 12.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscapeSplit) 1060.dp else 720.dp)
                    .align(Alignment.Center)
            ) {
                // Unified Top Bar: Back | Region Cycle Pill | Difficulty Multiplier | MAP/LIST Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad, vertical = if (isCompactLayout) 6.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RashPillIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            onClick = onBack,
                            tag = "tracks_back_button"
                        )
                        if (!isNarrowHeader) {
                            Text(
                                text = "TRACKS",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.sp,
                                    letterSpacing = 1.6.sp
                                ),
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrowHeader) 6.dp else 8.dp)
                    ) {
                        Surface(
                            onClick = {
                                val nextIdx = (WORLD_REGIONS.indexOf(activeRegion) + 1) % WORLD_REGIONS.size
                                val nextRegion = WORLD_REGIONS[nextIdx]
                                activeRegion = nextRegion
                                lockedHintIndex = -1
                                val first = if (nextRegion == "ALL") RashCatalog.tracks.firstOrNull()
                                else RashCatalog.tracks.firstOrNull { it.worldRegion == nextRegion }
                                if (first != null) previewIndex = first.index
                            },
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, RashBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tracks_region_cycle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (isNarrowHeader) 10.dp else 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = "Cycle region",
                                    tint = RashGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = activeRegion,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 0.8.sp,
                                        fontSize = if (isNarrowHeader) 11.sp else 12.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${filteredTracks.size}",
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = RashGold,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val entries = RashDifficulty.entries
                                val next = entries[(state.difficulty.ordinal + 1) % entries.size]
                                onSelectDifficulty(next)
                            },
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, RashBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tracks_difficulty_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (isNarrowHeader) 8.dp else 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(state.difficulty.accent)
                                )
                                Text(
                                    text = if (isNarrowHeader) {
                                        state.difficulty.shortLabel
                                    } else {
                                        "${state.difficulty.shortLabel} ×${String.format(Locale.US, "%.1f", state.difficulty.payoutMult)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = if (isNarrowHeader) 10.sp else 11.5.sp
                                    ),
                                    color = state.difficulty.accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { showMapMode = !showMapMode },
                        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                        color = RashSurfaceGlass,
                        border = BorderStroke(1.dp, RashBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("tracks_view_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isNarrowHeader) 0.dp else 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = if (showMapMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.Map,
                                contentDescription = if (showMapMode) "Switch to list view" else "Switch to world map",
                                tint = RashCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            if (!isNarrowHeader) {
                                Text(
                                    text = if (showMapMode) "LIST" else "MAP",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = RashCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Region Filter Rail shown on taller tablets/desktop or portrait screens
                if (!isCompactLayout) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(WORLD_REGIONS, key = { it }) { region ->
                            val sel = region == activeRegion
                            val count = remember(region) {
                                if (region == "ALL") RashCatalog.tracks.size
                                else RashCatalog.tracks.count { it.worldRegion == region }
                            }
                            Surface(
                                onClick = {
                                    activeRegion = region
                                    lockedHintIndex = -1
                                    val first = if (region == "ALL") RashCatalog.tracks.firstOrNull()
                                    else RashCatalog.tracks.firstOrNull { it.worldRegion == region }
                                    if (first != null) previewIndex = first.index
                                },
                                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                                color = if (sel) RashAmber else RashSurfaceElevated.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, if (sel) RashAmber else RashBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("region_chip_${region.lowercase(Locale.US)}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = region,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = if (sel) RashInk else TextPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                            fontSize = 11.sp
                                        ),
                                        color = if (sel) RashInk.copy(alpha = 0.78f) else TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = showMapMode,
                    label = "trackViewMode",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { isMap ->
                    if (isMap) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = hPad)
                                .padding(top = 2.dp, bottom = 10.dp)
                        ) {
                            val boxMaxHeight = maxHeight
                            val isShort = boxMaxHeight < 520.dp
                            val isVeryShort = boxMaxHeight < 300.dp

                            if (isLandscapeSplit) {
                                // LANDSCAPE TWO-PANE: World Map + Track Chips Left | Rich Dossier + Route Graph + Prev/Race/Next Right
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1.12f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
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

                                        TrackChipRail(
                                            filteredTracks = filteredTracks,
                                            trackRecords = state.trackRecords,
                                            previewIndex = previewIndex,
                                            onSelect = { previewIndex = it }
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(0.94f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        AnimatedContent(
                                            targetState = previewTrack,
                                            label = "dossierTransitionLandscape",
                                            modifier = Modifier.fillMaxSize()
                                        ) { t ->
                                            val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = true)
                                            val curPos = filteredTracks.indexOfFirst { it.index == t.index }.coerceAtLeast(0)
                                            SelectedTrackDossier(
                                                track = t,
                                                record = rec,
                                                compact = boxMaxHeight < 290.dp,
                                                fillHeight = true,
                                                onPrev = if (filteredTracks.size > 1) {
                                                    {
                                                        val prevPos = if (curPos == 0) filteredTracks.lastIndex else curPos - 1
                                                        previewIndex = filteredTracks[prevPos].index
                                                    }
                                                } else null,
                                                onNext = if (filteredTracks.size > 1) {
                                                    {
                                                        val nextPos = (curPos + 1) % filteredTracks.size
                                                        previewIndex = filteredTracks[nextPos].index
                                                    }
                                                } else null,
                                                onRace = { onSelectTrack(t.index) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                // PORTRAIT STACKED LAYOUT
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 8.dp)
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

                                    if (!isCompactLayout) {
                                        TrackChipRail(
                                            filteredTracks = filteredTracks,
                                            trackRecords = state.trackRecords,
                                            previewIndex = previewIndex,
                                            onSelect = { previewIndex = it }
                                        )
                                    }

                                    AnimatedContent(
                                        targetState = previewTrack,
                                        label = "dossierTransition"
                                    ) { t ->
                                        val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = true)
                                        val curPos = filteredTracks.indexOfFirst { it.index == t.index }.coerceAtLeast(0)
                                        SelectedTrackDossier(
                                            track = t,
                                            record = rec,
                                            compact = isShort || isVeryShort,
                                            onPrev = if (filteredTracks.size > 1) {
                                                {
                                                    val prevPos = if (curPos == 0) filteredTracks.lastIndex else curPos - 1
                                                    previewIndex = filteredTracks[prevPos].index
                                                }
                                            } else null,
                                            onNext = if (filteredTracks.size > 1) {
                                                {
                                                    val nextPos = (curPos + 1) % filteredTracks.size
                                                    previewIndex = filteredTracks[nextPos].index
                                                }
                                            } else null,
                                            onRace = { onSelectTrack(t.index) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // ZERO-SCROLL PAGINATED LIST VIEW
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = hPad, vertical = 4.dp)
                        ) {
                            val cols = if (maxWidth >= 660.dp) 3 else 2
                            val rows = if (maxHeight >= 285.dp) 3 else 2
                            val perPage = cols * rows
                            val totalPages = ((filteredTracks.size + perPage - 1) / perPage).coerceAtLeast(1)
                            val safePage = listPage.coerceIn(0, totalPages - 1)
                            val pageTracks = filteredTracks.drop(safePage * perPage).take(perPage)

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (lockedHintIndex >= 0) {
                                    EmotionBannerPill(
                                        text = "Top 3 Prev (#$lockedHintIndex)",
                                        icon = Icons.Rounded.Lock,
                                        tone = RashTone.GOLD,
                                        trailingText = "TAP",
                                        onClick = { lockedHintIndex = -1 },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pageTracks.chunked(cols).forEach { rowItems ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            rowItems.forEach { track ->
                                                val record = state.trackRecords[track.index] ?: TrackRecord(unlocked = true)
                                                Box(modifier = Modifier.weight(1f)) {
                                                    TrackCard(
                                                        track = track,
                                                        record = record,
                                                        isSelected = state.selectedTrackIndex == track.index,
                                                        showLockHint = lockedHintIndex == track.index,
                                                        onClick = {
                                                            if (record.unlocked) {
                                                                lockedHintIndex = -1
                                                                onSelectTrack(track.index)
                                                            } else {
                                                                lockedHintIndex = track.index
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            repeat(cols - rowItems.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }

                                if (totalPages > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RashPillIconButton(
                                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Previous tracks page",
                                            onClick = { listPage = if (safePage == 0) totalPages - 1 else safePage - 1 },
                                            bgColor = RashSurfaceElevated,
                                            borderColor = RashBorder,
                                            iconSize = 18.dp,
                                            tag = "tracks_page_prev"
                                        )
                                        Text(
                                            text = "PAGE ${safePage + 1} / $totalPages  •  ${filteredTracks.size} CIRCUITS",
                                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 11.5.sp,
                                                letterSpacing = 1.sp
                                            ),
                                            color = TextSecondary,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                        RashPillIconButton(
                                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "Next tracks page",
                                            onClick = { listPage = (safePage + 1) % totalPages },
                                            bgColor = RashSurfaceElevated,
                                            borderColor = RashBorder,
                                            iconSize = 18.dp,
                                            tag = "tracks_page_next"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackChipRail(
    filteredTracks: List<RashTrack>,
    trackRecords: Map<Int, TrackRecord>,
    previewIndex: Int,
    onSelect: (Int) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(filteredTracks, key = { it.index }) { t ->
            val rec = trackRecords[t.index] ?: TrackRecord(unlocked = true)
            val sel = t.index == previewIndex
            val iso = remember(t.country) { trackCountryCode(t.country) }
            Surface(
                onClick = { onSelect(t.index) },
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                color = if (sel) t.accent.copy(alpha = 0.22f) else RashSurfaceElevated.copy(alpha = 0.90f),
                border = BorderStroke(
                    width = if (sel) 1.4.dp else 1.dp,
                    color = if (sel) t.accent else RashBorder
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("track_chip_${t.index + 1}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (rec.unlocked) difficultyColor(t.difficultyTier)
                                else TextMuted.copy(alpha = 0.5f)
                            )
                    )
                    if (!rec.unlocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = "${t.index + 1}",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (sel) TextPrimary else if (rec.unlocked) t.accent else TextMuted,
                        maxLines = 1
                    )
                    Text(
                        text = iso,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (sel) TextSecondary else TextMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedTrackDossier(
    track: RashTrack,
    record: TrackRecord,
    compact: Boolean,
    fillHeight: Boolean = false,
    onPrev: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onRace: () -> Unit
) {
    val skyRes = skyResForTrack(track)
    val distLabel = track.displayDistanceLabel()
    val forks = remember(track.index) { RashCatalog.buildForks(track) }
    val isBoss = remember(track.index) { RashCatalog.isBossTrack(track.index) }
    val iso = remember(track.country) { trackCountryCode(track.country) }
    val weatherMeta = remember(track.biome.weather) { weatherBadgeMeta(track.biome.weather) }
    val surfaceMeta = remember(track.surfaceLabel) { surfaceBadgeMeta(track.surfaceLabel) }
    val prize = remember(track.index) { RashCatalog.effectivePrize(track) }

    Surface(
        shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
        color = RashSurface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, RashBorder),
        modifier = Modifier
            .fillMaxWidth()
            .let { if (fillHeight) it.fillMaxHeight() else it }
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (fillHeight) it.fillMaxHeight() else it.height(IntrinsicSize.Min) }
        ) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().alpha(if (record.unlocked) 0.24f else 0.11f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to RashSurface.copy(alpha = 0.85f),
                            1f to RashVoid.copy(alpha = 0.96f)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(listOf(track.accent, difficultyColor(track.difficultyTier)))
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (fillHeight) it.fillMaxHeight() else it }
                    .padding(start = 13.dp, end = 11.dp, top = if (compact) 7.dp else 9.dp, bottom = if (compact) 7.dp else 9.dp),
                verticalArrangement = if (fillHeight) Arrangement.SpaceBetween else Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
                        color = track.accent.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, track.accent.copy(alpha = 0.52f))
                    ) {
                        Text(
                            text = iso,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = track.accent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = if (compact) 14.5.sp else 16.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBoss) {
                        Surface(
                            shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
                            color = RashGoldSurface,
                            border = BorderStroke(0.9.dp, RashGold.copy(alpha = 0.8f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = RashGold,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "BOSS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 9.sp
                                    ),
                                    color = RashGold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    HeatFlameRow(tier = track.difficultyTier, iconSize = 12)
                }

                if (!compact && track.subtitle.isNotBlank()) {
                    Text(
                        text = track.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!compact) {
                    val archetype = remember(track.index) { com.satishkumardhule.apexrash.rash.TerrainArchetype.forTrack(track) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VisualMetaChip(
                            icon = Icons.Rounded.Speed,
                            label = archetype.shortBadge,
                            color = track.accent
                        )
                        KeepSideBadge(isLeftHandTraffic = track.isLeftHandTraffic, compact = false)
                        VisualMetaChip(
                            icon = weatherMeta.icon,
                            label = weatherMeta.label,
                            color = weatherMeta.color
                        )
                        VisualMetaChip(
                            icon = surfaceMeta.icon,
                            label = surfaceMeta.label,
                            color = surfaceMeta.color
                        )
                        VisualMetaChip(
                            icon = Icons.Rounded.Speed,
                            label = "$distLabel • ${track.rivalCount} RIVALS",
                            color = TextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Biome sky-to-horizon visual mood strip
                            val moodLabel = when {
                                track.biome.isNight && track.biome.wetAsphalt -> "NIGHT • WET"
                                track.biome.isNight -> "NIGHT RUN"
                                track.biome.wetAsphalt -> "WET GLOSS"
                                track.biome.weather == com.satishkumardhule.apexrash.rash.RashWeather.SNOW -> "ALPINE SNOW"
                                track.biome.weather == com.satishkumardhule.apexrash.rash.RashWeather.DUST -> "DESERT DUST"
                                else -> "GOLDEN HOUR"
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            0f to track.biome.skyTop,
                                            0.48f to track.biome.skyMid,
                                            0.82f to track.biome.skyHorizon,
                                            1f to track.biome.sunColor
                                        )
                                    )
                                    .border(
                                        width = 0.9.dp,
                                        color = track.accent.copy(alpha = 0.45f),
                                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                                    )
                                    .padding(horizontal = 7.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = moodLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 1.sp
                                    ),
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1
                                )
                            }

                            TrackRouteGraph(
                                forks = forks,
                                trackLengthMeters = track.lengthMeters,
                                trackAccent = track.accent,
                                routeCombos = track.routeComboCount,
                                compact = false
                            )
                        }

                        TrackMiniCircuitPreview(
                            track = track,
                            modifier = Modifier
                                .size(width = 92.dp, height = 66.dp)
                                .testTag("track_mini_circuit_${track.index + 1}")
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                            color = RashGoldSurface,
                            border = BorderStroke(1.dp, RashGold.copy(alpha = 0.60f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = RashGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "$$prize",
                                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                                    color = RashGold,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        when {
                            record.bestPlace > 0 -> {
                                val timeStr = if (record.bestTimeSec > 0f) {
                                    " • ${String.format(Locale.US, "%.1fs", record.bestTimeSec)}"
                                } else ""
                                Text(
                                    text = "BEST ${placeLabel(record.bestPlace)}$timeStr",
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = RashGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            !record.unlocked -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = RashGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "TOP 3 PREV TO UNLOCK",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp
                                        ),
                                        color = RashGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            else -> {
                                Text(
                                    text = "${track.rivalCount} RIVALS • READY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = RashGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (onPrev != null && onNext != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RashPillIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Previous track",
                                onClick = onPrev,
                                bgColor = RashSurfaceElevated,
                                borderColor = RashBorder,
                                iconSize = 18.dp,
                                tag = "map_prev_track"
                            )
                            StickyPrimaryCta(
                                text = if (!record.unlocked) "LOCKED" else "RACE",
                                onClick = onRace,
                                tone = if (!record.unlocked) RashTone.NEUTRAL else RashTone.EMBER,
                                enabled = record.unlocked,
                                leadingIcon = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                                height = 48.dp,
                                fontSizeSp = 15f,
                                tag = "map_race_button",
                                pulseSheen = record.unlocked,
                                modifier = Modifier.weight(1f)
                            )
                            RashPillIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Next track",
                                onClick = onNext,
                                bgColor = RashSurfaceElevated,
                                borderColor = RashBorder,
                                iconSize = 18.dp,
                                tag = "map_next_track"
                            )
                        }
                    } else {
                        StickyPrimaryCta(
                            text = if (!record.unlocked) "LOCKED" else "RACE",
                            onClick = onRace,
                            tone = if (!record.unlocked) RashTone.NEUTRAL else RashTone.EMBER,
                            enabled = record.unlocked,
                            leadingIcon = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                            height = 48.dp,
                            fontSizeSp = 15f,
                            tag = "map_race_button",
                            pulseSheen = record.unlocked,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackMiniCircuitPreview(
    track: RashTrack,
    modifier: Modifier = Modifier
) {
    val loopPts = remember(track.index) {
        buildNormalizedCircuitLoop(
            trackIndex = track.index,
            segments = RashCatalog.buildSegments(track),
            sampleCount = 64
        )
    }
    val loopPath = remember { Path() }
    Surface(
        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
        color = Color(0xEA060C16),
        border = BorderStroke(1.dp, track.accent.copy(alpha = 0.58f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
                val n = loopPts.size / 2
                if (n < 4) return@Canvas
                loopPath.rewind()
                for (i in 0 until n) {
                    val px = loopPts[i * 2] * size.width
                    val py = loopPts[i * 2 + 1] * size.height
                    if (i == 0) loopPath.moveTo(px, py) else loopPath.lineTo(px, py)
                }
                loopPath.close()

                drawPath(
                    path = loopPath,
                    color = track.accent.copy(alpha = 0.28f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = loopPath,
                    color = Color(0xFF1F2B3F),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = loopPath,
                    color = track.accent.copy(alpha = 0.90f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Start/Finish marker
                val sx = loopPts[0] * size.width
                val sy = loopPts[1] * size.height
                drawCircle(color = Color(0xFFFFD166), radius = 3.dp.toPx(), center = Offset(sx, sy))
                // Exit marker (~85% around loop)
                val exitIdx = (n * 0.85f).toInt().coerceIn(0, n - 1)
                val ex = loopPts[exitIdx * 2] * size.width
                val ey = loopPts[exitIdx * 2 + 1] * size.height
                drawCircle(color = Color(0xFF4ADE80), radius = 2.6.dp.toPx(), center = Offset(ex, ey))
            }
            Text(
                text = "LOOP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = TextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}
