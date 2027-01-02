package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashBorderSubtle
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
    onOpenStore: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenControls: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onSelectDifficulty: (RashDifficulty) -> Unit = {},
    onLaunchDaily: (Int) -> Unit = {}
) {
    val dailyChallenge = state.dailyChallenge ?: remember {
        com.satishkumardhule.apexrash.rash.DailyChallengeEngine.buildForDay(
            com.satishkumardhule.apexrash.rash.DailyChallengeEngine.currentEpochDay()
        )
    }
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
    val heroDrift = ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (state.calmMode) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse),
        label = "heroDrift"
    )
    val emberPhase = ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (state.calmMode) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "emberPhase"
    )
    val claimBadgeCount = state.monetization.claimableCount

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
            .testTag("home_3d_stage")
    ) {
        // 1. PHOTOREALISTIC AAA GOLDEN-HOUR PURSUIT KEY ART WITH SUBTLE KEN BURNS DRIFT
        Image(
            painter = painterResource(id = R.drawable.img_hero_keyart),
            contentDescription = "Road Slam coastal highway pursuit key art",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = heroDrift.value
                    val scale = 1.04f + 0.045f * p
                    scaleX = scale
                    scaleY = scale
                    translationX = (p - 0.5f) * -22f
                    translationY = (p - 0.5f) * 10f
                }
        )

        // Subtle atmospheric golden-hour dust motes & asphalt embers (disabled in calmMode)
        if (!state.calmMode) {
            HomeAmbientEmbers(
                phase = emberPhase.value,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Balanced framing scrims preserving crisp hero cars while keeping HUD chrome razor sharp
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
            val isUltraShort = maxHeight < 370.dp
            val isShort = maxHeight < 680.dp
            val isNarrow = maxWidth < 380.dp
            val hPad = when {
                isNarrow -> 10.dp
                isLandscapeSplit -> if (isUltraShort) 14.dp else 18.dp
                else -> 18.dp
            }
            val vPad = when {
                isUltraShort -> 5.dp
                isVeryShort -> 7.dp
                isShort -> 10.dp
                else -> 14.dp
            }

            val portraitScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (!isLandscapeSplit) it.verticalScroll(portraitScroll) else it }
                    .widthIn(max = if (isLandscapeSplit) 1080.dp else 580.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = if (isLandscapeSplit) Arrangement.SpaceBetween else Arrangement.spacedBy(10.dp)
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
                                            .background(RashCyan)
                                    )
                                    Text(
                                        text = "${bike.name} • ${track.name}".uppercase(Locale.US),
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
                        if (isLandscapeSplit) {
                            val isVip = state.monetization.entitlements.isProVip
                            Surface(
                                onClick = onOpenStore,
                                shape = HomeChipShape,
                                color = if (isVip) RashGreen.copy(alpha = 0.2f) else RashGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, if (isVip) RashGreen.copy(alpha = 0.75f) else RashGold.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("rash_vip_badge_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = if (isVip) "VIP" else "PASS T${state.monetization.currentPassTier}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 13.sp,
                                            letterSpacing = 1.sp
                                        ),
                                        color = if (isVip) RashGreen else RashGold,
                                        maxLines = 1
                                    )
                                    if (claimBadgeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(RashCrimson)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = onOpenStore,
                            shape = HomeChipShape,
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, RashBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("rash_cash_shop_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 11.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 13.dp)
                                        .background(RashGreen)
                                )
                                Text(
                                    text = "$${fmt.format(state.cash)}",
                                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                                        fontSize = 14.5.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CutCornerShape(4.dp))
                                        .background(RashGold.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(id = R.string.cd_open_shop),
                                        tint = RashGold,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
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

                if (isLandscapeSplit) {
                    Spacer(modifier = Modifier.weight(1f))
                    // LANDSCAPE TWO-ZONE SPLIT: Bottom-Left Editorial Title + Telemetry | Bottom-Right Launch Deck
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
                            verticalArrangement = Arrangement.spacedBy(if (isVeryShort) 8.dp else 12.dp)
                        ) {
                            HomeWordmarkLockup(
                                eyebrow = "SIGNAL TRAP • ${track.name.uppercase(Locale.US)}",
                                titleSizeSp = when {
                                    isUltraShort -> 42f
                                    isVeryShort -> 46f
                                    else -> 58f
                                },
                                stackedOverlapDp = if (isVeryShort) -8 else -10
                            )

                            HomeTelemetryStrip(
                                state = state,
                                trackDisplaySpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                                speedUnit = track.speedUnitLabel,
                                compact = isVeryShort,
                                fillWidth = false
                            )

                            HomeDailyLoopPill(
                                challenge = dailyChallenge,
                                claimBadgeCount = claimBadgeCount,
                                streakDays = state.monetization.dailyStreakDay,
                                passTier = state.monetization.currentPassTier,
                                nextMission = state.monetization.dailyMissions.firstOrNull { !it.claimed },
                                onLaunchDaily = { onLaunchDaily(dailyChallenge.trackIndex) },
                                onOpenStore = onOpenStore
                            )
                        }

                        // Right Launch Deck
                        Column(
                            modifier = Modifier.widthIn(min = 292.dp, max = 382.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isUltraShort) 4.dp else if (isVeryShort) 6.dp else 8.dp)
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
                                height = if (isUltraShort) 48.dp else if (isVeryShort) 50.dp else 54.dp,
                                tag = "rash_race_button",
                                pulseSheen = !state.calmMode,
                                modifier = Modifier.fillMaxWidth()
                            )

                            HomeDockedNavDeck(
                                onOpenGarage = onOpenGarage,
                                onOpenTracks = onOpenTracks,
                                onOpenStore = onOpenStore,
                                showShopDot = claimBadgeCount > 0,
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
                            .padding(bottom = if (isShort) 12.dp else 20.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 14.dp)
                    ) {
                        HomeWordmarkLockup(
                            eyebrow = "SIGNAL TRAP • ${track.name.uppercase(Locale.US)}",
                            titleSizeSp = when {
                                isShort -> 46f
                                isNarrow -> 56f
                                else -> 68f
                            },
                            stackedOverlapDp = if (isShort) -8 else -12
                        )

                        HomeTelemetryStrip(
                            state = state,
                            trackDisplaySpeed = "${track.displaySpeed(state.topSpeedEver.toFloat())}",
                            speedUnit = track.speedUnitLabel,
                            compact = isShort,
                            fillWidth = true
                        )

                        HomeDailyLoopPill(
                            challenge = dailyChallenge,
                            claimBadgeCount = claimBadgeCount,
                            streakDays = state.monetization.dailyStreakDay,
                            passTier = state.monetization.currentPassTier,
                            nextMission = state.monetization.dailyMissions.firstOrNull { !it.claimed },
                            onLaunchDaily = { onLaunchDaily(dailyChallenge.trackIndex) },
                            onOpenStore = onOpenStore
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
                            onOpenStore = onOpenStore,
                            showShopDot = claimBadgeCount > 0,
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
private fun HomeDailyLoopPill(
    challenge: com.satishkumardhule.apexrash.rash.DailyCircuitChallenge,
    claimBadgeCount: Int,
    streakDays: Int,
    passTier: Int,
    nextMission: com.satishkumardhule.apexrash.monetization.DailyMission?,
    onLaunchDaily: () -> Unit,
    onOpenStore: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onLaunchDaily,
            shape = HomeChipShape,
            color = RashSurfaceGlass,
            border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.72f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("home_daily_circuit_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Launch daily seeded circuit",
                    tint = RashCyan,
                    modifier = Modifier.size(14.dp)
                )
                Column {
                    Text(
                        text = if (challenge.attemptedToday) {
                            "DAILY • BEST ${challenge.bestScoreToday}/${challenge.parScore}"
                        } else {
                            "DAILY • PAR ${challenge.parScore}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = BodyFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = RashCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = challenge.trackName.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Surface(
            onClick = onOpenStore,
            shape = HomeChipShape,
            color = RashSurfaceGlass,
            border = BorderStroke(1.dp, if (claimBadgeCount > 0) RashGold else RashBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("home_streak_chip")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "DAY ${streakDays.coerceIn(1, 7)}/7 • PASS T$passTier",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (claimBadgeCount > 0) RashGold else TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = when {
                        claimBadgeCount > 0 -> "$claimBadgeCount READY • CLAIM"
                        nextMission != null -> "${nextMission.progress}/${nextMission.target} ${nextMission.title}"
                        else -> "PASS T$passTier"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (claimBadgeCount > 0) RashGold else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                text = "ROAD",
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
                text = "SLAM",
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
                modifier = Modifier.padding(start = 8.dp)
            )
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
    onOpenStore: () -> Unit,
    showShopDot: Boolean,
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
            icon = Icons.Rounded.Storefront,
            label = stringResource(id = R.string.rash_action_shop),
            onClick = onOpenStore,
            tag = "rash_shop_button",
            tint = RashGold,
            showDot = showShopDot,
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
    tag: String? = null,
    tint: Color = TextPrimary,
    showDot: Boolean = false
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
            .padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(RashCrimson)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.4.sp
            ),
            color = if (tint == TextPrimary) TextSecondary else tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeAmbientEmbers(
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val count = 18
        for (i in 0 until count) {
            val seed = (i * 0.173f) % 1f
            val yProg = ((seed + phase * (0.45f + (i % 3) * 0.18f)) % 1f)
            val xBase = ((i * 0.317f) % 1f) * w
            val xDrift = sin((yProg * 2.0 * PI) + i).toFloat() * 18f
            val y = h * (1.05f - yProg * 1.1f)
            val alpha = (sin(yProg * PI).toFloat() * 0.36f).coerceIn(0f, 0.36f)
            val r = (1.6f + (i % 3) * 1.1f) * (0.85f + 0.3f * cos(i.toFloat()))
            val col = if (i % 4 == 0) RashGold else Color(0xFFFFD98A)
            drawCircle(
                color = col.copy(alpha = alpha),
                radius = r,
                center = Offset(xBase + xDrift, y)
            )
        }
    }
}
