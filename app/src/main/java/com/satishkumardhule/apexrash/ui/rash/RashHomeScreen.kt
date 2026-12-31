package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashMonetizationCatalog
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashBorderSubtle
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

// Balanced sunlit-to-asphalt framing scrim keeping HUD chrome crisp over bright sky & highway art
// while leaving the center highway perspective clear and vibrant.
private val HomeVerticalScrim = Brush.verticalGradient(
    0.0f to Color(0x98090D14),
    0.18f to Color(0x1E090D14),
    0.46f to Color(0x00090D14),
    0.68f to Color(0x8E090D14),
    0.88f to Color(0xDD090D14),
    1.0f to Color(0xF5090D14)
)
private val HomeEdgeVignette = Brush.horizontalGradient(
    0.0f to Color(0x76090D14),
    0.26f to Color(0x00090D14),
    0.72f to Color(0x00090D14),
    1.0f to Color(0x82090D14)
)
private val HomeChipShape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
private val HomeTileShape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp)
private val HomeTitleShadow = Shadow(color = Color(0xD8000000), offset = Offset(0f, 5f), blurRadius = 18f)

/**
 * Refined Noir Asphalt & Signal Volt Motorsport Home screen.
 * Landscape-first 2-column poster split keeps the sunlit highway focal center unobstructed,
 * anchors the stacked editorial SIGNAL TRAP wordmark & telemetry bottom-left, and docks
 * the full 5-tier Difficulty bar, RACE launch slab, and navigation deck bottom-right.
 */
@Composable
fun RashHomeScreen(
    state: RashUiState,
    onRace: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenControls: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onSelectDifficulty: (RashDifficulty) -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenRoadPass: () -> Unit = {},
    onOpenContracts: () -> Unit = {},
    onOpenDailyCalendar: () -> Unit = {},
    onOpenDailyEvent: () -> Unit = {},
    onOpenHowToPlay: () -> Unit = {}
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val operator = remember(state.selectedOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first()
    }
    val bike = remember(state.playerBikeId) {
        RashCatalog.bikeById(state.playerBikeId)
    }

    val ambientTransition = rememberInfiniteTransition(label = "homeAmbient")
    val heroPhase = ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (state.calmMode) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "heroPhase"
    )
    val blinkPhase = ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing), RepeatMode.Restart),
        label = "heroBlink"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
            .testTag("home_3d_stage")
    ) {
        // 1. SUNLIT STYLIZED SIGNAL TRAP HIGHWAY KEY ART
        SignalTrapHeroBackdrop(
            phase = heroPhase.value,
            blinkOn = state.calmMode || blinkPhase.value < 0.54f,
            modifier = Modifier.fillMaxSize()
        )

        // Balanced framing scrims for crisp edge legibility without dimming the highway center
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HomeVerticalScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HomeEdgeVignette)
        )

        // 2. ADAPTIVE EDITORIAL POSTER LAYOUT
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isLandscapeSplit = maxWidth > maxHeight && maxWidth >= 560.dp
            val isVeryShort = maxHeight < 420.dp
            val isShort = maxHeight < 680.dp
            val isNarrow = maxWidth < 380.dp
            val hPad = when {
                isNarrow -> 12.dp
                isLandscapeSplit -> 20.dp
                else -> 20.dp
            }
            val vPad = when {
                isVeryShort -> 8.dp
                isShort -> 10.dp
                else -> 14.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscapeSplit) 1080.dp else 580.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // TOP HEADER STRIP: Operator + Active Rig pill on left | Cash + Audio + Controls on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenProfile,
                            shape = HomeChipShape,
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, RashBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("rash_profile_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 16.dp)
                                        .background(RashMagenta)
                                )
                                Text(
                                    text = operator.callsign,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.sp,
                                        letterSpacing = 1.4.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (isLandscapeSplit) {
                            Surface(
                                shape = HomeChipShape,
                                color = RashSurfaceGlass,
                                border = BorderStroke(1.dp, RashBorderSubtle),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(Color(state.rankedLeague.accentHex))
                                    )
                                    Text(
                                        text = "${state.rankedLeague.title} • ${bike.name} • ★ ${state.totalTrackStars}".uppercase(Locale.US),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = BodyFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 6.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RashCrownPill(
                            tokens = state.tokens,
                            onClick = onOpenStore,
                            modifier = Modifier.testTag("rash_crown_pill")
                        )
                        RashCashPill(formattedCash = fmt.format(state.cash))
                        RashPillIconButton(
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "How to play Signal Trap",
                            onClick = onOpenHowToPlay,
                            tint = RashCyan,
                            borderColor = RashCyan.copy(alpha = 0.55f),
                            bgColor = RashSurfaceGlass,
                            iconSize = 19.dp,
                            tag = "rash_howtoplay_button"
                        )
                        RashPillIconButton(
                            icon = if (state.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                            contentDescription = if (state.musicEnabled) "Mute music" else "Unmute music",
                            onClick = onToggleMusic,
                            tint = if (state.musicEnabled) TextPrimary else TextMuted,
                            borderColor = RashBorder,
                            bgColor = RashSurfaceGlass,
                            iconSize = 19.dp,
                            tag = "rash_quick_mute_button"
                        )
                        RashPillIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = stringResource(id = R.string.cd_controls_button),
                            onClick = onOpenControls,
                            tint = TextPrimary,
                            borderColor = RashBorder,
                            bgColor = RashSurfaceGlass,
                            iconSize = 19.dp,
                            tag = "rash_controls_button"
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (isLandscapeSplit) {
                    // LANDSCAPE TWO-ZONE SPLIT: Bottom-Left Editorial Title + LiveOps + Telemetry | Bottom-Right Launch Deck
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Left Anchor Column
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .padding(bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isVeryShort) 6.dp else 10.dp)
                        ) {
                            HomeWordmarkLockup(
                                eyebrow = "${track.name.uppercase(Locale.US)} • HIGHWAY EXIT",
                                titleSizeSp = if (isVeryShort) 44f else 54f,
                                stackedOverlapDp = if (isVeryShort) -8 else -10
                            )

                            HomeLiveOpsStrip(
                                state = state,
                                onOpenStore = onOpenStore,
                                onOpenRoadPass = onOpenRoadPass,
                                onOpenContracts = onOpenContracts,
                                onOpenDailyCalendar = onOpenDailyCalendar,
                                onOpenDailyEvent = onOpenDailyEvent
                            )

                            HomeTelemetryStrip(
                                state = state,
                                trackDisplaySpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                                speedUnit = track.speedUnitLabel,
                                compact = isVeryShort,
                                fillWidth = false
                            )
                        }

                        // Right Launch Deck
                        Column(
                            modifier = Modifier.widthIn(min = 300.dp, max = 382.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isVeryShort) 6.dp else 8.dp)
                        ) {
                            HomeDifficultyBar(
                                selectedDifficulty = state.difficulty,
                                onSelectDifficulty = onSelectDifficulty,
                                compact = isVeryShort
                            )

                            StickyPrimaryCta(
                                text = stringResource(id = R.string.rash_action_race),
                                subtitle = null,
                                onClick = onRace,
                                tone = RashTone.EMBER,
                                leadingIcon = Icons.Rounded.Flag,
                                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                height = if (isVeryShort) 50.dp else 54.dp,
                                tag = "rash_race_button",
                                pulseSheen = !state.calmMode,
                                modifier = Modifier.fillMaxWidth()
                            )

                            HomeDockedNavDeck(
                                onOpenGarage = onOpenGarage,
                                onOpenTracks = onOpenTracks,
                                onOpenProfile = onOpenProfile,
                                onOpenSettings = onOpenSettings
                            )
                        }
                    }
                } else {
                    // PORTRAIT STACKED LAYOUT
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isShort) 10.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 10.dp)
                    ) {
                        HomeWordmarkLockup(
                            eyebrow = "${track.name.uppercase(Locale.US)} • HIGHWAY EXIT",
                            titleSizeSp = when {
                                isShort -> 44f
                                isNarrow -> 54f
                                else -> 66f
                            },
                            stackedOverlapDp = if (isShort) -8 else -12
                        )

                        HomeLiveOpsStrip(
                            state = state,
                            onOpenStore = onOpenStore,
                            onOpenRoadPass = onOpenRoadPass,
                            onOpenContracts = onOpenContracts,
                            onOpenDailyCalendar = onOpenDailyCalendar,
                            onOpenDailyEvent = onOpenDailyEvent
                        )

                        HomeTelemetryStrip(
                            state = state,
                            trackDisplaySpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                            speedUnit = track.speedUnitLabel,
                            compact = isShort,
                            fillWidth = true
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 10.dp)
                    ) {
                        HomeDifficultyBar(
                            selectedDifficulty = state.difficulty,
                            onSelectDifficulty = onSelectDifficulty,
                            compact = isShort
                        )

                        StickyPrimaryCta(
                            text = stringResource(id = R.string.rash_action_race),
                            subtitle = null,
                            onClick = onRace,
                            tone = RashTone.EMBER,
                            leadingIcon = Icons.Rounded.Flag,
                            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            height = if (isShort) 54.dp else 60.dp,
                            tag = "rash_race_button",
                            pulseSheen = !state.calmMode,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HomeDockedNavDeck(
                            onOpenGarage = onOpenGarage,
                            onOpenTracks = onOpenTracks,
                            onOpenProfile = onOpenProfile,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeWordmarkLockup(
    eyebrow: String,
    titleSizeSp: Float,
    stackedOverlapDp: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 22.dp, height = 2.dp)
                    .background(RashMagenta)
            )
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.6.sp,
                    shadow = HomeTitleShadow
                ),
                color = Color(0xFFE2E8F0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(stackedOverlapDp.dp)) {
            Text(
                text = "SIGNAL",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = titleSizeSp.sp,
                    lineHeight = (titleSizeSp * 0.96f).sp,
                    letterSpacing = 2.sp,
                    fontStyle = FontStyle.Italic,
                    shadow = HomeTitleShadow
                ),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "TRAP",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = titleSizeSp.sp,
                    lineHeight = (titleSizeSp * 0.96f).sp,
                    letterSpacing = 2.4.sp,
                    fontStyle = FontStyle.Italic,
                    shadow = HomeTitleShadow
                ),
                color = RashMagenta,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}

@Composable
private fun HomeLiveOpsStrip(
    state: RashUiState,
    onOpenStore: () -> Unit,
    onOpenRoadPass: () -> Unit,
    onOpenContracts: () -> Unit,
    onOpenDailyCalendar: () -> Unit,
    onOpenDailyEvent: () -> Unit
) {
    val today = remember { System.currentTimeMillis() / 86_400_000L }
    val passTier = RashMonetizationCatalog.currentPassTier(state.roadPassXp)
    val passClaimable = state.claimablePassCount
    val contractsClaimable = state.claimableContractsCount
    val dailyReady = state.lastLoginClaimEpochDay != today || state.dailySupplySpinDay != today
    val dailyEventReady = state.dailyFeaturedCompletedDay != today

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            LiveOpsPill(
                label = if (state.vipActive) "STORE VIP" else "STORE",
                accent = RashGold,
                badgeCount = if (!state.starterPackPurchased) 1 else 0,
                showDot = false,
                tag = "home_store_button",
                onClick = onOpenStore
            )
        }
        item {
            LiveOpsPill(
                label = "PASS T$passTier",
                accent = RashCyan,
                badgeCount = passClaimable,
                showDot = false,
                tag = "home_pass_button",
                onClick = onOpenRoadPass
            )
        }
        item {
            LiveOpsPill(
                label = "CONTRACTS",
                accent = RashMagenta,
                badgeCount = contractsClaimable,
                showDot = false,
                tag = "home_contracts_button",
                onClick = onOpenContracts
            )
        }
        item {
            LiveOpsPill(
                label = "DAILY",
                accent = RashGreen,
                badgeCount = 0,
                showDot = dailyReady,
                tag = "home_daily_button",
                onClick = onOpenDailyCalendar
            )
        }
        item {
            LiveOpsPill(
                label = "BOUNTY",
                accent = RashAmber,
                badgeCount = 0,
                showDot = dailyEventReady,
                tag = "home_bounty_button",
                onClick = onOpenDailyEvent
            )
        }
    }
}

@Composable
private fun LiveOpsPill(
    label: String,
    accent: Color,
    badgeCount: Int,
    showDot: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = HomeTileShape,
        color = RashSurfaceGlass,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.68f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 14.dp)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.8.sp
                ),
                color = TextPrimary,
                maxLines = 1
            )
            if (badgeCount > 0) {
                Surface(
                    shape = CutCornerShape(4.dp),
                    color = accent
                ) {
                    Text(
                        text = "$badgeCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = RashInk,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            } else if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun HomeTelemetryStrip(
    state: RashUiState,
    trackDisplaySpeed: String,
    speedUnit: String,
    compact: Boolean,
    fillWidth: Boolean
) {
    Row(
        modifier = Modifier
            .let { if (fillWidth) it.fillMaxWidth() else it }
            .clip(HomeTileShape)
            .background(RashSurfaceGlass)
            .border(1.dp, RashBorderSubtle, HomeTileShape)
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
        horizontalArrangement = if (fillWidth) Arrangement.SpaceBetween else Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterStat(Icons.Rounded.DirectionsCar, "${state.totalTakedowns}", "BAITED")
        Box(modifier = Modifier.size(width = 1.dp, height = 16.dp).background(RashBorder))
        PosterStat(Icons.Rounded.Speed, trackDisplaySpeed, speedUnit)
        Box(modifier = Modifier.size(width = 1.dp, height = 16.dp).background(RashBorder))
        PosterStat(Icons.Rounded.EmojiEvents, "×${state.winStreak}", "STREAK")
    }
}

@Composable
private fun HomeDifficultyBar(
    selectedDifficulty: RashDifficulty,
    onSelectDifficulty: (RashDifficulty) -> Unit,
    compact: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HomeChipShape)
            .background(RashSurfaceGlass)
            .border(1.dp, RashBorder, HomeChipShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        RashDifficulty.entries.forEach { diff ->
            val selected = selectedDifficulty == diff
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(HomeTileShape)
                    .background(if (selected) RashMagenta else Color.Transparent)
                    .clickable { onSelectDifficulty(diff) }
                    .testTag("home_difficulty_${diff.name.lowercase(Locale.US)}")
                    .padding(vertical = if (compact) 3.dp else 4.dp)
            ) {
                Text(
                    text = diff.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = if (selected) RashInk else TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = "×${String.format(Locale.US, "%.1f", diff.payoutMult)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    ),
                    color = if (selected) RashInk.copy(alpha = 0.78f) else TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeDockedNavDeck(
    onOpenGarage: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HomeChipShape)
            .background(RashSurfaceGlass)
            .border(1.dp, RashBorder, HomeChipShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FramelessNavTab(
            icon = Icons.Rounded.Build,
            label = stringResource(id = R.string.rash_action_garage),
            onClick = onOpenGarage,
            tag = "rash_garage_button",
            modifier = Modifier.weight(1f)
        )
        Box(modifier = Modifier.size(width = 1.dp, height = 22.dp).background(RashBorderSubtle))
        FramelessNavTab(
            icon = Icons.Rounded.Map,
            label = stringResource(id = R.string.rash_action_tracks),
            onClick = onOpenTracks,
            tag = "rash_tracks_button",
            modifier = Modifier.weight(1f)
        )
        Box(modifier = Modifier.size(width = 1.dp, height = 22.dp).background(RashBorderSubtle))
        FramelessNavTab(
            icon = Icons.Rounded.Badge,
            label = stringResource(id = R.string.rash_action_profile),
            onClick = onOpenProfile,
            tag = "rash_profile_quick_button",
            modifier = Modifier.weight(1f)
        )
        Box(modifier = Modifier.size(width = 1.dp, height = 22.dp).background(RashBorderSubtle))
        FramelessNavTab(
            icon = Icons.Rounded.Settings,
            label = stringResource(id = R.string.cd_settings_button).uppercase(Locale.US),
            onClick = onOpenSettings,
            tag = "rash_settings_button",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PosterStat(
    icon: ImageVector,
    value: String,
    unit: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.merge(NumericTextStyle).copy(
                fontFamily = DisplayFontFamily,
                fontSize = 15.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = TextPrimary,
            maxLines = 1
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = BodyFontFamily,
                fontSize = 9.sp,
                letterSpacing = 0.6.sp
            ),
            color = TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun FramelessNavTab(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null
) {
    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                letterSpacing = 0.7.sp
            ),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
