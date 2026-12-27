package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashStoryline
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeather
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.TrackRecord
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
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

    val filteredTracks = remember(activeRegion) {
        if (activeRegion == "ALL") RashCatalog.tracks
        else RashCatalog.tracks.filter { it.worldRegion == activeRegion }
    }
    val previewTrack = remember(previewIndex) {
        RashCatalog.tracks.getOrElse(previewIndex) { RashCatalog.tracks.first() }
    }
    val isIllegal = state.riderProfile.licenseStatus == RashLicenseStatus.CONFISCATED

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
                        0f to Color(0xF004050B),
                        0.55f to Color(0xDE090C18),
                        1f to Color(0xFA04050B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Sleek compact top bar: back icon | region pill | MAP/LIST toggle chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RashPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back),
                    onClick = onBack,
                    tag = "tracks_back_button"
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RashSurfaceElevated.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, RashGold.copy(alpha = 0.45f)),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = RashGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (activeRegion == "ALL") "WORLD" else activeRegion,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filteredTracks.size}",
                            style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                            color = RashGold,
                            maxLines = 1
                        )
                    }
                }

                // Cycleable Difficulty multiplier pill (>=48dp touch target)
                Surface(
                    onClick = {
                        val entries = RashDifficulty.entries
                        val next = entries[(state.difficulty.ordinal + 1) % entries.size]
                        onSelectDifficulty(next)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = state.difficulty.accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, state.difficulty.accent.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tracks_difficulty_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(state.difficulty.accent)
                        )
                        Text(
                            text = "${state.difficulty.shortLabel} ×${String.format(Locale.US, "%.1f", state.difficulty.payoutMult)}",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.sp
                            ),
                            color = state.difficulty.accent,
                            maxLines = 1
                        )
                    }
                }

                // Compact MAP / LIST toggle chip with >=48dp touch target
                Surface(
                    onClick = { showMapMode = !showMapMode },
                    shape = RoundedCornerShape(10.dp),
                    color = RashCyanSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tracks_view_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (showMapMode) Icons.Rounded.ViewList else Icons.Rounded.Map,
                            contentDescription = if (showMapMode) "Switch to list view" else "Switch to world map",
                            tint = RashCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (showMapMode) "LIST" else "MAP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = RashCyan,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isIllegal || state.entryErrorMessage != null) {
                EmotionBannerPill(
                    text = state.entryErrorMessage ?: "REVOKED • +35% ILLEGAL BUY-IN",
                    icon = if (state.entryErrorMessage != null) Icons.Rounded.Warning else Icons.Rounded.Gavel,
                    tone = RashTone.DANGER,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("tracks_illegal_banner")
                )
            }

            // Ultra-compact world region filter rail
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 3.dp),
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
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) RashCyan else RashSurfaceElevated.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, if (sel) RashCyan else RashBorder),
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
                                color = if (sel) RashNitroInk else TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 11.sp
                                ),
                                color = if (sel) RashNitroInk.copy(alpha = 0.78f) else TextMuted,
                                maxLines = 1
                            )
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
                            .padding(horizontal = 12.dp)
                            .padding(top = 4.dp, bottom = 8.dp)
                    ) {
                        val isShort = maxHeight < 500.dp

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
                                    .then(
                                        if (isShort) Modifier.heightIn(min = 148.dp, max = 225.dp)
                                        else Modifier.heightIn(min = 180.dp)
                                    )
                            )

                            // Compact scrollable track selector rail (tier dot + # + ISO code)
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                items(filteredTracks, key = { it.index }) { t ->
                                    val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = t.index == 0)
                                    val sel = t.index == previewIndex
                                    val iso = remember(t.country) { trackCountryCode(t.country) }
                                    Surface(
                                        onClick = { previewIndex = t.index },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) t.accent.copy(alpha = 0.24f) else RashSurfaceElevated.copy(alpha = 0.90f),
                                        border = BorderStroke(
                                            width = if (sel) 1.5.dp else 0.9.dp,
                                            color = if (sel) t.accent else RashBorder
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .testTag("track_chip_${t.index + 1}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp
                                                ),
                                                color = if (sel) TextSecondary else TextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Pinned bottom Selected-Track Launch Card
                            AnimatedContent(
                                targetState = previewTrack,
                                label = "dossierTransition"
                            ) { t ->
                                val rec = state.trackRecords[t.index] ?: TrackRecord(unlocked = t.index == 0)
                                val entryFee = RashStoryline.entryFeeCash(t, state.riderProfile.licenseStatus, state.cash)
                                SelectedTrackDossier(
                                    track = t,
                                    record = rec,
                                    isIllegal = isIllegal,
                                    entryFee = entryFee,
                                    canAfford = state.cash >= entryFee,
                                    compact = isShort,
                                    onRace = { onSelectTrack(t.index) }
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (lockedHintIndex >= 0) {
                            EmotionBannerPill(
                                text = "Top 3 Prev (#$lockedHintIndex)",
                                icon = Icons.Rounded.Lock,
                                tone = RashTone.GOLD,
                                trailingText = "TAP",
                                onClick = { lockedHintIndex = -1 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredTracks, key = { it.index }) { track ->
                                val record = state.trackRecords[track.index] ?: TrackRecord(unlocked = track.index == 0)
                                val entryFee = RashStoryline.entryFeeCash(track, state.riderProfile.licenseStatus, state.cash)
                                TrackCard(
                                    track = track,
                                    record = record,
                                    isSelected = state.selectedTrackIndex == track.index,
                                    isIllegal = isIllegal,
                                    entryFee = entryFee,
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
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedTrackDossier(
    track: RashTrack,
    record: TrackRecord,
    isIllegal: Boolean,
    entryFee: Int,
    canAfford: Boolean,
    compact: Boolean,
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
        shape = RoundedCornerShape(18.dp),
        color = RashSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.3.dp, track.accent.copy(alpha = if (record.unlocked) 0.78f else 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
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
                            0f to Color(0xD80A101B),
                            1f to Color(0xF5080B12)
                        )
                    )
            )

            // Crisp left tier accent bar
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
                    .padding(start = 13.dp, end = 11.dp, top = if (compact) 8.dp else 10.dp, bottom = if (compact) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
            ) {
                // Row 1: Country ISO + Track Name + Boss/Heat flames
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = track.accent.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, track.accent.copy(alpha = 0.65f))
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
                            shape = RoundedCornerShape(6.dp),
                            color = RashGoldSurface,
                            border = BorderStroke(0.9.dp, RashGold)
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

                // Row 2: Visual cue badges (KEEP arrow + Weather + Surface + Distance/Unit)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                        label = "$distLabel • ${track.speedUnitLabel}",
                        color = TextSecondary
                    )
                }

                // Row 3: Compact multi-path fork graph
                TrackRouteGraph(
                    forks = forks,
                    trackLengthMeters = track.lengthMeters,
                    trackAccent = track.accent,
                    routeCombos = track.routeComboCount,
                    compact = compact
                )

                // Row 4: Prize gold pill + Best/Lock cue + Bold RACE CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = RashGoldSurface,
                                border = BorderStroke(1.dp, RashGold.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                            if (isIllegal) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = RashDangerSurface,
                                    border = BorderStroke(0.9.dp, if (canAfford) RashAmber else RashCrimson)
                                ) {
                                    Text(
                                        text = if (entryFee > 0) "-$$entryFee" else "$0",
                                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                        color = if (canAfford) RashAmber else RashCrimsonSoft,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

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
                                        text = "Top 3 Prev",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = RashGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            else -> {
                                Text(
                                    text = "${track.rivalCount} RIVALS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    StickyPrimaryCta(
                        text = when {
                            !record.unlocked -> "LOCKED"
                            isIllegal && entryFee > 0 -> "RUN $$entryFee"
                            isIllegal -> "RUN $0"
                            else -> "RACE"
                        },
                        onClick = onRace,
                        tone = when {
                            !record.unlocked -> RashTone.NEUTRAL
                            isIllegal -> RashTone.DANGER
                            else -> RashTone.EMBER
                        },
                        enabled = record.unlocked,
                        leadingIcon = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        height = 48.dp,
                        tag = "map_race_button",
                        modifier = Modifier.widthIn(min = 122.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackCard(
    track: RashTrack,
    record: TrackRecord,
    isSelected: Boolean,
    isIllegal: Boolean,
    entryFee: Int,
    showLockHint: Boolean,
    onClick: () -> Unit
) {
    val skyRes = skyResForTrack(track)
    val iso = remember(track.country) { trackCountryCode(track.country) }
    val weatherMeta = remember(track.biome.weather) { weatherBadgeMeta(track.biome.weather) }
    val surfaceMeta = remember(track.surfaceLabel) { surfaceBadgeMeta(track.surfaceLabel) }
    val prize = remember(track.index) { RashCatalog.effectivePrize(track) }
    val isBoss = remember(track.index) { RashCatalog.isBossTrack(track.index) }
    val tierColor = difficultyColor(track.difficultyTier)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (record.unlocked) RashSurface.copy(alpha = 0.92f) else Color(0xCC0A0F18),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = when {
                showLockHint -> RashGold.copy(alpha = 0.85f)
                isSelected && record.unlocked -> track.accent.copy(alpha = 0.92f)
                record.unlocked -> RashBorder
                else -> Color(0x2894A3B8)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("track_card_${track.index + 1}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .alpha(if (record.unlocked) 1f else 0.72f)
        ) {
            Image(
                painter = painterResource(id = skyRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().alpha(if (record.unlocked) 0.24f else 0.10f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color(0xEE080C14),
                            0.65f to Color(0xCC0B111E),
                            1f to Color(0x9E0B111E)
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tier accent edge strip
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(if (record.unlocked) tierColor else TextMuted.copy(alpha = 0.45f))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Line 1: Tier dot + # + Name + Country ISO + Prize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (record.unlocked) tierColor else TextMuted)
                        )
                        Text(
                            text = "${track.index + 1}",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                            color = TextMuted,
                            maxLines = 1
                        )
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isBoss) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Boss track",
                                tint = RashGold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color(0xCC111926),
                            border = BorderStroke(0.7.dp, track.accent.copy(alpha = 0.50f))
                        ) {
                            Text(
                                text = iso,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp
                                ),
                                color = track.accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    // Line 2: Weather/Surface icons + lane arrow + heat flames + prize / lock hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = weatherMeta.icon,
                            contentDescription = weatherMeta.label,
                            tint = weatherMeta.color,
                            modifier = Modifier.size(13.dp)
                        )
                        Icon(
                            imageVector = surfaceMeta.icon,
                            contentDescription = surfaceMeta.label,
                            tint = surfaceMeta.color,
                            modifier = Modifier.size(13.dp)
                        )
                        KeepSideBadge(isLeftHandTraffic = track.isLeftHandTraffic, compact = true)
                        HeatFlameRow(tier = track.difficultyTier, iconSize = 10)
                        Spacer(modifier = Modifier.weight(1f))
                        if (showLockHint || !record.unlocked) {
                            Text(
                                text = "Top 3 Prev",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (showLockHint) RashGold else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (isIllegal) {
                            Text(
                                text = if (entryFee > 0) "-$$entryFee" else "$0",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 10.sp
                                ),
                                color = RashCrimsonSoft,
                                maxLines = 1
                            )
                        } else if (record.bestPlace > 0) {
                            Text(
                                text = placeLabel(record.bestPlace),
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 10.sp
                                ),
                                color = RashGreen,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "$$prize",
                            style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                            color = RashGold,
                            maxLines = 1
                        )
                    }
                }

                // Right compact action indicator
                Box(
                    modifier = Modifier
                        .padding(end = 9.dp)
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (record.unlocked) track.accent.copy(alpha = 0.22f)
                            else RashSurfaceElevated
                        )
                        .then(
                            if (record.unlocked) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(track.accent.copy(alpha = 0.30f), Color.Transparent)
                                    )
                                )
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (record.unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        contentDescription = if (record.unlocked) "Race track" else "Locked",
                        tint = if (record.unlocked) track.accent else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepSideBadge(
    isLeftHandTraffic: Boolean,
    compact: Boolean
) {
    val accent = if (isLeftHandTraffic) RashCyan else RashGold
    val surface = if (isLeftHandTraffic) RashCyanSurface else RashGoldSurface
    val arrow = if (isLeftHandTraffic) {
        Icons.AutoMirrored.Rounded.ArrowBack
    } else {
        Icons.AutoMirrored.Rounded.ArrowForward
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = surface,
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 4.dp else 6.dp,
                vertical = if (compact) 1.dp else 3.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!compact) {
                Text(
                    text = "KEEP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = accent,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = arrow,
                contentDescription = if (isLeftHandTraffic) "Keep left" else "Keep right",
                tint = accent,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
        }
    }
}

@Composable
private fun VisualMetaChip(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = RashSurfaceElevated.copy(alpha = 0.90f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeatFlameRow(
    tier: Int,
    iconSize: Int
) {
    val activeCount = tier.coerceIn(1, 5)
    val flameColor = difficultyColor(activeCount)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        for (i in 1..5) {
            Icon(
                imageVector = Icons.Rounded.Whatshot,
                contentDescription = null,
                tint = if (i <= activeCount) flameColor else Color(0x3394A3B8),
                modifier = Modifier.size(iconSize.dp)
            )
        }
    }
}

private data class BadgeVisual(
    val icon: ImageVector,
    val label: String,
    val color: Color
)

private fun weatherBadgeMeta(weather: RashWeather): BadgeVisual = when (weather) {
    RashWeather.CLEAR -> BadgeVisual(Icons.Rounded.WbSunny, "DRY", RashGold)
    RashWeather.DUST -> BadgeVisual(Icons.Rounded.Grain, "DUST", RashAmber)
    RashWeather.SNOW -> BadgeVisual(Icons.Rounded.AcUnit, "SNOW", RashCyanSoft)
    RashWeather.RAIN -> BadgeVisual(Icons.Rounded.WaterDrop, "RAIN", RashCyan)
}

private fun surfaceBadgeMeta(surfaceLabel: String): BadgeVisual {
    val s = surfaceLabel.uppercase(Locale.US)
    return when {
        s.contains("ICE") || s.contains("SNOW") || s.contains("FROST") || s.contains("GLACIER") ->
            BadgeVisual(Icons.Rounded.AcUnit, "ICE", RashCyanSoft)
        s.contains("MUD") || s.contains("SWAMP") || s.contains("MONSOON") || s.contains("WET") || s.contains("DAMP") || s.contains("MIST") ->
            BadgeVisual(Icons.Rounded.WaterDrop, if (s.contains("MUD")) "MUD" else "WET", RashCyan)
        s.contains("SAND") || s.contains("SALT") || s.contains("DESERT") || s.contains("SAVANNA") ->
            BadgeVisual(Icons.Rounded.Grain, "SAND", RashGold)
        s.contains("DIRT") || s.contains("GRAVEL") || s.contains("ROCK") || s.contains("COBBLE") || s.contains("POTHOLE") ->
            BadgeVisual(Icons.Rounded.Terrain, "DIRT", RashAmber)
        else ->
            BadgeVisual(Icons.Rounded.Speed, "ROAD", RashGreen)
    }
}

private fun difficultyColor(tier: Int): Color = when (tier) {
    1 -> RashGreen
    2 -> RashCyanSoft
    3 -> RashGold
    4 -> RashAmber
    else -> RashCrimsonSoft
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
    routeCombos: Int,
    compact: Boolean
) {
    val branchPath = remember { Path() }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xC8080D15),
        border = BorderStroke(0.8.dp, trackAccent.copy(alpha = 0.34f)),
        modifier = Modifier.fillMaxWidth().testTag("track_route_graph")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AltRoute,
                        contentDescription = null,
                        tint = trackAccent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${forks.size} FORKS",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 9.5.sp
                        ),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$routeCombos ROUTES",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 9.5.sp
                    ),
                    color = trackAccent,
                    maxLines = 1
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 20.dp else 24.dp)
            ) {
                val padX = 7.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val cy = size.height * 0.5f
                val spreadY = size.height * 0.38f
                val totalM = trackLengthMeters.coerceAtLeast(1f)

                drawLine(
                    color = Color(0x4594A3B8),
                    start = Offset(padX, cy),
                    end = Offset(size.width - padX, cy),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )

                for (i in 0 until forks.size) {
                    val fork = forks[i]
                    val sx = padX + (fork.startZ / totalM).coerceIn(0.02f, 0.94f) * usableW
                    val cx = padX + (fork.commitZ / totalM).coerceIn(0.03f, 0.95f) * usableW
                    val ex = padX + (fork.endZ / totalM).coerceIn(0.06f, 0.98f) * usableW
                    val midX = (cx + ex) * 0.5f

                    val leftIsShortcut = fork.left.lengthFactor < 0.96f
                    val rightIsShortcut = fork.right.lengthFactor < 0.96f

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
                        style = Stroke(width = (if (leftIsShortcut) 2.0f else 1.4f).dp.toPx(), cap = StrokeCap.Round)
                    )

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
                        style = Stroke(width = (if (rightIsShortcut) 2.0f else 1.4f).dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = Offset(sx, cy))
                    drawCircle(color = trackAccent, radius = 1.9.dp.toPx(), center = Offset(ex, cy))
                }

                drawCircle(color = RashGreen, radius = 3.2.dp.toPx(), center = Offset(padX, cy))
                drawCircle(color = RashGold, radius = 3.8.dp.toPx(), center = Offset(size.width - padX, cy))
                drawCircle(color = RashNitroInk, radius = 1.6.dp.toPx(), center = Offset(size.width - padX, cy))
            }
        }
    }
}
