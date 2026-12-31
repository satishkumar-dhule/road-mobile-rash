package com.satishkumardhule.apexrash.ui.rash

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.ContractKind
import com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashGraphicsQuality
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale

private val ModalSurfaceBrush = Brush.verticalGradient(
    listOf(
        Color(0x780B1422), // Sleek translucent frosted obsidian glass (3D scene shines through)
        Color(0x8A06090F)
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RashOverlayHost(
    state: RashUiState,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onNextTrack: (Int) -> Unit,
    onOpenTracks: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onGoHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseOverlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleEngine: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onToggleHaptics: () -> Unit,
    onToggleCalmMode: () -> Unit = {},
    onSelectGraphicsQuality: (RashGraphicsQuality) -> Unit = {},
    onSfxVolumeChange: (Float) -> Unit = {},
    onEngineVolumeChange: (Float) -> Unit = {},
    onMusicVolumeChange: (Float) -> Unit = {},
    onHapticIntensityChange: (Float) -> Unit = {},
    onPreviewEngine: () -> Unit = {},
    onPreviewImpact: () -> Unit = {},
    onPreviewSiren: () -> Unit = {},
    onPreviewRadio: () -> Unit = {},
    onPreviewBullet: () -> Unit = {},
    onPreviewBusted: () -> Unit = {},
    onPreviewVictory: () -> Unit = {},
    onTabClick: () -> Unit = {},
    onOpenControls: () -> Unit = {},
    onSelectSteerMode: (RashSteerMode) -> Unit = {},
    onSelectJoystickStyle: (RashJoystickStyle) -> Unit = {},
    onSelectHandedness: (RashHandedness) -> Unit = {},
    onSteerSensitivityChange: (Float) -> Unit = {},
    onSteerDeadzoneChange: (Float) -> Unit = {},
    onControlScaleChange: (Float) -> Unit = {},
    onHudOpacityChange: (Float) -> Unit = {},
    onToggleRoadDrag: () -> Unit = {},
    onToggleJoystickBrakePull: () -> Unit = {},
    onToggleInvertTilt: () -> Unit = {},
    onTiltSample: (Float) -> Unit = {},
    onCalibrateTiltZero: () -> Unit = {},
    onAdjustSteerY: (Float) -> Unit = {},
    onAdjustActionY: (Float) -> Unit = {},
    onApplyControlPreset: (RashControlPreset) -> Unit = {},
    onResetControlDefaults: () -> Unit = {},
    onSelectDifficulty: (RashDifficulty) -> Unit = {},
    onContinueEndless: () -> Unit = {},
    onPurchaseStoreProduct: (String) -> Unit = {},
    onClaimDailyCrate: () -> Unit = {},
    onClaimPassReward: (Int, Boolean) -> Unit = { _, _ -> },
    onClaimContract: (ContractKind) -> Unit = {},
    onClaimDailyLogin: () -> Unit = {},
    onLaunchDailyEvent: () -> Unit = {},
    onClaimDoubleCash: () -> Unit = {},
    onContinueEmergencyRepair: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenRoadPass: () -> Unit = {}
) {
    val overlay = state.overlay
    if (overlay is RashOverlay.None) return

    val backDismissible = overlay is RashOverlay.Settings ||
        overlay is RashOverlay.Controls ||
        overlay is RashOverlay.Store ||
        overlay is RashOverlay.RoadPass ||
        overlay is RashOverlay.Contracts ||
        overlay is RashOverlay.DailyCalendar ||
        overlay is RashOverlay.HowToPlay ||
        overlay is RashOverlay.DailyEvent

    BackHandler(enabled = backDismissible) {
        onCloseOverlay()
    }

    RashTiltSensorEffect(
        enabled = overlay is RashOverlay.Controls && state.controlConfig.steerMode == RashSteerMode.TILT,
        onTiltDeg = onTiltSample
    )

    val enterProgress = remember(overlay) { Animatable(0f) }
    LaunchedEffect(overlay) {
        enterProgress.snapTo(0f)
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
    }
    val modalAccent = when (overlay) {
        RashOverlay.Paused -> RashGold
        RashOverlay.Settings, RashOverlay.Controls -> RashCyan
        RashOverlay.Store, RashOverlay.DailyCalendar -> RashGold
        RashOverlay.RoadPass, RashOverlay.HowToPlay -> RashCyan
        RashOverlay.Contracts -> RashMagenta
        RashOverlay.DailyEvent -> RashAmber
        is RashOverlay.RaceFinish -> if (overlay.place <= 3) RashGold else RashGreen
        is RashOverlay.RaceFail -> RashCrimson
        RashOverlay.None -> RashBorder
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .alpha(enterProgress.value)
            .background(Color(0x35060910))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscapeModal = maxWidth > maxHeight && maxWidth >= 560.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    if (backDismissible) onCloseOverlay()
                }
        )
        val cardScale = 0.94f + 0.06f * enterProgress.value
        val modalMaxWidth = when (overlay) {
            RashOverlay.Controls -> if (isLandscapeModal) 780.dp else 460.dp
            RashOverlay.Store, RashOverlay.RoadPass -> if (isLandscapeModal) 740.dp else 480.dp
            RashOverlay.Contracts, RashOverlay.DailyCalendar -> if (isLandscapeModal) 680.dp else 460.dp
            RashOverlay.HowToPlay, RashOverlay.DailyEvent -> if (isLandscapeModal) 600.dp else 440.dp
            is RashOverlay.RaceFinish, is RashOverlay.RaceFail -> if (isLandscapeModal) 520.dp else 460.dp
            RashOverlay.Settings -> if (isLandscapeModal) 700.dp else 420.dp
            RashOverlay.Paused -> if (isLandscapeModal) 460.dp else 400.dp
            RashOverlay.None -> 420.dp
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = modalMaxWidth)
                .scale(cardScale)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
            )
            Surface(
                shape = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, modalAccent.copy(alpha = 0.78f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
                    .background(ModalSurfaceBrush)
            ) {
                when (overlay) {
                    RashOverlay.None -> Unit
                    RashOverlay.Paused -> PausedModalContent(
                        state = state,
                        onResume = onResume,
                        onRetry = onRetry,
                        onOpenControls = onOpenControls,
                        onOpenGarage = onOpenGarage,
                        onOpenSettings = onOpenSettings,
                        onGoHome = onGoHome
                    )
                    RashOverlay.Settings -> SettingsModalContent(
                        state = state,
                        onCloseOverlay = onCloseOverlay,
                        onToggleSound = onToggleSound,
                        onToggleEngine = onToggleEngine,
                        onToggleMusic = onToggleMusic,
                        onToggleHaptics = onToggleHaptics,
                        onToggleCalmMode = onToggleCalmMode,
                        onSelectGraphicsQuality = onSelectGraphicsQuality,
                        onSfxVolumeChange = onSfxVolumeChange,
                        onEngineVolumeChange = onEngineVolumeChange,
                        onMusicVolumeChange = onMusicVolumeChange,
                        onHapticIntensityChange = onHapticIntensityChange,
                        onPreviewEngine = onPreviewEngine,
                        onPreviewImpact = onPreviewImpact,
                        onPreviewSiren = onPreviewSiren,
                        onPreviewRadio = onPreviewRadio,
                        onPreviewBullet = onPreviewBullet,
                        onPreviewBusted = onPreviewBusted,
                        onPreviewVictory = onPreviewVictory,
                        onTabClick = onTabClick,
                        onOpenControls = onOpenControls,
                        onSelectDifficulty = onSelectDifficulty
                    )
                    RashOverlay.Controls -> RashControlsStudioModal(
                        state = state,
                        onClose = onCloseOverlay,
                        onSelectSteerMode = onSelectSteerMode,
                        onSelectJoystickStyle = onSelectJoystickStyle,
                        onSelectHandedness = onSelectHandedness,
                        onSensitivityChange = onSteerSensitivityChange,
                        onDeadzoneChange = onSteerDeadzoneChange,
                        onScaleChange = onControlScaleChange,
                        onOpacityChange = onHudOpacityChange,
                        onToggleRoadDrag = onToggleRoadDrag,
                        onToggleJoystickBrakePull = onToggleJoystickBrakePull,
                        onToggleInvertTilt = onToggleInvertTilt,
                        onCalibrateTiltZero = onCalibrateTiltZero,
                        onAdjustSteerY = onAdjustSteerY,
                        onAdjustActionY = onAdjustActionY,
                        onApplyPreset = onApplyControlPreset,
                        onResetDefaults = onResetControlDefaults
                    )
                    is RashOverlay.RaceFinish -> RashRaceFinishModal(
                        state = state,
                        overlay = overlay,
                        onNextTrack = onNextTrack,
                        onRetry = onRetry,
                        onContinueEndless = onContinueEndless,
                        onOpenGarage = onOpenGarage,
                        onOpenTracks = onOpenTracks,
                        onOpenProfile = onOpenProfile,
                        onClaimDoubleCash = onClaimDoubleCash,
                        onOpenRoadPass = onOpenRoadPass
                    )
                    is RashOverlay.RaceFail -> RashRaceFailModal(
                        state = state,
                        overlay = overlay,
                        onRetry = onRetry,
                        onOpenGarage = onOpenGarage,
                        onOpenProfile = onOpenProfile,
                        onGoHome = onGoHome,
                        onContinueEmergencyRepair = onContinueEmergencyRepair,
                        onOpenStore = onOpenStore
                    )
                    RashOverlay.Store -> RashStoreModal(
                        state = state,
                        onPurchaseProduct = onPurchaseStoreProduct,
                        onClaimDailyCrate = onClaimDailyCrate,
                        onClose = onCloseOverlay
                    )
                    RashOverlay.RoadPass -> RashRoadPassModal(
                        state = state,
                        onClaimTier = onClaimPassReward,
                        onUpgradeElitePass = { onPurchaseStoreProduct("road_pass_elite") },
                        onClose = onCloseOverlay
                    )
                    RashOverlay.Contracts -> RashContractsModal(
                        state = state,
                        onClaimContract = onClaimContract,
                        onClose = onCloseOverlay
                    )
                    RashOverlay.DailyCalendar -> RashDailyCalendarModal(
                        state = state,
                        onClaimDailyLogin = onClaimDailyLogin,
                        onClose = onCloseOverlay
                    )
                    RashOverlay.DailyEvent -> RashDailyEventModal(
                        state = state,
                        onLaunchDailyEvent = onLaunchDailyEvent,
                        onClose = onCloseOverlay
                    )
                    RashOverlay.HowToPlay -> RashHowToPlayModal(
                        onClose = onCloseOverlay
                    )
                }
            }
        }
    }
}

@Composable
private fun PausedModalContent(
    state: RashUiState,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onOpenControls: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenSettings: () -> Unit,
    onGoHome: () -> Unit
) {
    val curTrack = remember(state.selectedTrackIndex) { RashCatalog.trackByIndex(state.selectedTrackIndex) }
    val lapBadge = if (state.endlessMode) "LAP ${state.currentLap} • ENDLESS" else "LAP ${state.currentLap}/${state.totalLaps}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = null, tint = RashGold, modifier = Modifier.size(22.dp))
                Text(
                    text = "PAUSED",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = DisplayFontFamily,
                        letterSpacing = 2.2.sp
                    ),
                    color = RashGold
                )
            }
            Text(
                text = "${curTrack.name} • $lapBadge",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                ),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(color = RashGold.copy(alpha = 0.20f))
        RashPrimaryCta(
            text = "RESUME",
            leadingIcon = Icons.Rounded.PlayArrow,
            onClick = onResume,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rash_resume_button")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RashSecondaryModalButton("RESTART", Icons.Rounded.Refresh, onRetry, TextPrimary, Modifier.weight(1f))
            RashSecondaryModalButton(
                label = "CONTROLS",
                icon = Icons.Rounded.Tune,
                onClick = onOpenControls,
                textColor = RashCyan,
                modifier = Modifier
                    .weight(1f)
                    .testTag("pause_controls_button")
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            RashSecondaryModalButton("GARAGE", Icons.Rounded.Build, onOpenGarage, RashGold, Modifier.weight(1f))
            RashSecondaryModalButton("SETTINGS", Icons.AutoMirrored.Rounded.VolumeUp, onOpenSettings, TextSecondary, Modifier.weight(1f))
            RashSecondaryModalButton("MENU", Icons.Rounded.Home, onGoHome, TextSecondary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SettingsModalContent(
    state: RashUiState,
    onCloseOverlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleEngine: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleCalmMode: () -> Unit,
    onSelectGraphicsQuality: (RashGraphicsQuality) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onEngineVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onHapticIntensityChange: (Float) -> Unit,
    onPreviewEngine: () -> Unit,
    onPreviewImpact: () -> Unit,
    onPreviewSiren: () -> Unit,
    onPreviewRadio: () -> Unit,
    onPreviewBullet: () -> Unit,
    onPreviewBusted: () -> Unit,
    onPreviewVictory: () -> Unit,
    onTabClick: () -> Unit,
    onOpenControls: () -> Unit,
    onSelectDifficulty: (RashDifficulty) -> Unit
) {
    val allOn = state.musicEnabled && state.engineEnabled && state.soundEnabled
    val sfxOnly = !state.musicEnabled && (state.engineEnabled || state.soundEnabled)
    val allMuted = !state.musicEnabled && !state.engineEnabled && !state.soundEnabled
    var settingsTab by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 540.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashSurfaceElevated,
                        border = BorderStroke(1.dp, RashBorder)
                    ) {
                        Icon(
                            if (settingsTab == 0) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = RashCyan,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp)
                        )
                    }
                    Text(
                        text = "SETTINGS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 15.sp,
                            letterSpacing = 1.6.sp
                        ),
                        color = TextPrimary
                    )
                }
                RashPillIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onCloseOverlay,
                    bgColor = RashSurfaceElevated,
                    borderColor = RashBorder,
                    iconSize = 18.dp
                )
            }

            CompactSegmentedTabs(
                tabs = listOf("AUDIO", "GAME"),
                selectedIndex = settingsTab,
                onSelect = {
                    if (settingsTab != it) {
                        settingsTab = it
                        onTabClick()
                    }
                },
                accentColor = RashCyan,
                selectedContentColor = RashInk,
                icons = listOf(Icons.AutoMirrored.Rounded.VolumeUp, Icons.Rounded.Tune),
                tagPrefix = "settings_tab"
            )

            if (settingsTab == 0) {
                SettingsAudioTab(
                    isWide = isWide,
                    state = state,
                    allOn = allOn,
                    sfxOnly = sfxOnly,
                    allMuted = allMuted,
                    onToggleMusic = onToggleMusic,
                    onToggleEngine = onToggleEngine,
                    onToggleSound = onToggleSound,
                    onToggleHaptics = onToggleHaptics,
                    onMusicVolumeChange = onMusicVolumeChange,
                    onEngineVolumeChange = onEngineVolumeChange,
                    onSfxVolumeChange = onSfxVolumeChange,
                    onHapticIntensityChange = onHapticIntensityChange,
                    onPreviewEngine = onPreviewEngine,
                    onPreviewImpact = onPreviewImpact,
                    onPreviewSiren = onPreviewSiren,
                    onPreviewRadio = onPreviewRadio,
                    onPreviewBullet = onPreviewBullet,
                    onPreviewBusted = onPreviewBusted,
                    onPreviewVictory = onPreviewVictory
                )
            } else {
                SettingsGameTab(
                    isWide = isWide,
                    state = state,
                    onSelectDifficulty = onSelectDifficulty,
                    onToggleCalmMode = onToggleCalmMode,
                    onSelectGraphicsQuality = onSelectGraphicsQuality,
                    onOpenControls = onOpenControls
                )
            }
        }
    }
}

@Composable
private fun SettingsAudioTab(
    isWide: Boolean,
    state: RashUiState,
    allOn: Boolean,
    sfxOnly: Boolean,
    allMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleEngine: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onEngineVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onHapticIntensityChange: (Float) -> Unit,
    onPreviewEngine: () -> Unit,
    onPreviewImpact: () -> Unit,
    onPreviewSiren: () -> Unit,
    onPreviewRadio: () -> Unit,
    onPreviewBullet: () -> Unit,
    onPreviewBusted: () -> Unit,
    onPreviewVictory: () -> Unit
) {
    val presetRow = @Composable {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AudioPresetChip(
                label = "ALL ON",
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                active = allOn,
                accent = RashGreen,
                onClick = {
                    if (!state.musicEnabled) onToggleMusic()
                    if (!state.engineEnabled) onToggleEngine()
                    if (!state.soundEnabled) onToggleSound()
                },
                modifier = Modifier.weight(1f)
            )
            AudioPresetChip(
                label = "NO MUSIC",
                icon = Icons.Rounded.MusicOff,
                active = sfxOnly,
                accent = RashGold,
                onClick = {
                    if (state.musicEnabled) onToggleMusic()
                    if (!state.engineEnabled) onToggleEngine()
                    if (!state.soundEnabled) onToggleSound()
                },
                modifier = Modifier.weight(1f)
            )
            AudioPresetChip(
                label = "MUTE",
                icon = Icons.AutoMirrored.Rounded.VolumeOff,
                active = allMuted,
                accent = RashCrimsonSoft,
                onClick = {
                    if (state.musicEnabled) onToggleMusic()
                    if (state.engineEnabled) onToggleEngine()
                    if (state.soundEnabled) onToggleSound()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    val slidersCard = @Composable {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = RashSurface,
            border = BorderStroke(1.dp, RashBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                CompactAudioSliderRow(
                    icon = Icons.Rounded.MusicNote,
                    label = "MUSIC",
                    value = state.musicVolume,
                    checked = state.musicEnabled,
                    accent = RashCyan,
                    onToggle = onToggleMusic,
                    onValueChange = onMusicVolumeChange,
                    switchTag = "rash_music_switch",
                    sliderTag = "rash_music_slider"
                )
                HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                CompactAudioSliderRow(
                    icon = Icons.Rounded.Speed,
                    label = "ENGINE",
                    value = state.engineVolume,
                    checked = state.engineEnabled,
                    accent = RashAmber,
                    onToggle = onToggleEngine,
                    onValueChange = onEngineVolumeChange,
                    switchTag = "rash_engine_switch",
                    sliderTag = "rash_engine_slider"
                )
                HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                CompactAudioSliderRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "SFX",
                    value = state.sfxVolume,
                    checked = state.soundEnabled,
                    accent = RashGold,
                    onToggle = onToggleSound,
                    onValueChange = onSfxVolumeChange,
                    switchTag = "rash_sound_switch",
                    sliderTag = "rash_sfx_slider"
                )
                HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                CompactAudioSliderRow(
                    icon = Icons.Rounded.Vibration,
                    label = "HAPTICS",
                    value = state.hapticIntensity,
                    checked = state.hapticsEnabled,
                    accent = RashCyanSoft,
                    onToggle = onToggleHaptics,
                    onValueChange = onHapticIntensityChange,
                    switchTag = "rash_haptics_switch",
                    sliderTag = "rash_haptics_slider"
                )
            }
        }
    }

    val previewRows = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AudioPresetChip(
                    label = "REV",
                    icon = Icons.Rounded.Speed,
                    active = state.engineEnabled,
                    accent = RashAmber,
                    onClick = onPreviewEngine,
                    modifier = Modifier.weight(1f).testTag("settings_test_rev")
                )
                AudioPresetChip(
                    label = "HIT",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    active = state.soundEnabled,
                    accent = RashGold,
                    onClick = onPreviewImpact,
                    modifier = Modifier.weight(1f).testTag("settings_test_hit")
                )
                AudioPresetChip(
                    label = "SIREN",
                    icon = Icons.Rounded.LocalPolice,
                    active = state.soundEnabled,
                    accent = RashCyan,
                    onClick = onPreviewSiren,
                    modifier = Modifier.weight(1f).testTag("settings_test_siren")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AudioPresetChip(
                    label = "RADIO",
                    icon = Icons.Rounded.CellTower,
                    active = state.soundEnabled,
                    accent = RashCyanSoft,
                    onClick = onPreviewRadio,
                    modifier = Modifier.weight(1f).testTag("settings_test_radio")
                )
                AudioPresetChip(
                    label = "BULLET",
                    icon = Icons.Rounded.GpsFixed,
                    active = state.soundEnabled,
                    accent = RashAmber,
                    onClick = onPreviewBullet,
                    modifier = Modifier.weight(1f).testTag("settings_test_bullet")
                )
                AudioPresetChip(
                    label = "BUSTED",
                    icon = Icons.Rounded.Gavel,
                    active = state.soundEnabled,
                    accent = RashCrimson,
                    onClick = onPreviewBusted,
                    modifier = Modifier.weight(1f).testTag("settings_test_busted")
                )
                AudioPresetChip(
                    label = "WIN",
                    icon = Icons.Rounded.EmojiEvents,
                    active = state.soundEnabled,
                    accent = RashGreen,
                    onClick = onPreviewVictory,
                    modifier = Modifier.weight(1f).testTag("settings_test_victory")
                )
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1.08f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slidersCard()
            }
            Column(
                modifier = Modifier.weight(0.92f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "QUICK PRESETS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = TextSecondary
                )
                presetRow()
                Text(
                    text = "SOUND CHECK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = TextSecondary
                )
                previewRows()
            }
        }
    } else {
        presetRow()
        slidersCard()
        previewRows()
    }
}

@Composable
private fun SettingsGameTab(
    isWide: Boolean,
    state: RashUiState,
    onSelectDifficulty: (RashDifficulty) -> Unit,
    onToggleCalmMode: () -> Unit,
    onSelectGraphicsQuality: (RashGraphicsQuality) -> Unit,
    onOpenControls: () -> Unit
) {
    val difficultyCard = @Composable {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = RashSurface,
            border = BorderStroke(1.dp, RashBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "DIFFICULTY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.9.sp
                    ),
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RashDifficulty.entries.forEach { diff ->
                        val selected = state.difficulty == diff
                        Surface(
                            onClick = { onSelectDifficulty(diff) },
                            shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                            color = if (selected) diff.accent.copy(alpha = 0.22f) else RashSurfaceElevated,
                            border = BorderStroke(
                                if (selected) 1.3.dp else 0.9.dp,
                                if (selected) diff.accent else RashBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("difficulty_${diff.name.lowercase(Locale.US)}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = diff.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 10.5.sp
                                    ),
                                    color = if (selected) diff.accent else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val resolvedTier = EffectiveGraphicsTier.resolve(
        state.graphicsQuality,
        Build.VERSION.SDK_INT,
        state.calmMode
    )
    val graphicsCard = @Composable {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = RashSurface,
            border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GRAPHICS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = resolvedTier.badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.5.sp
                        ),
                        color = RashCyan
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    RashGraphicsQuality.entries.forEach { opt ->
                        val selected = state.graphicsQuality == opt
                        Surface(
                            onClick = { onSelectGraphicsQuality(opt) },
                            shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                            color = if (selected) RashCyanSurface else RashSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) RashCyan else RashBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("graphics_quality_${opt.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 10.5.sp
                                    ),
                                    color = if (selected) RashCyan else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val calmModeCard = @Composable {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = if (state.calmMode) RashSurfaceElevated else RashSurface,
            border = BorderStroke(1.dp, if (state.calmMode) RashGreen.copy(alpha = 0.6f) else RashBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
                .clickable(onClick = onToggleCalmMode)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = RashGreen, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "CALM MODE",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Reduces flashes & edge streaks",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = state.calmMode,
                    onCheckedChange = { onToggleCalmMode() },
                    modifier = Modifier.testTag("rash_calm_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RashNitroInk,
                        checkedTrackColor = RashGreen,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = RashVoid
                    )
                )
            }
        }
    }

    val controlsCard = @Composable {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = RashCyanSurface,
            border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.66f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
                .clickable(onClick = onOpenControls)
                .testTag("settings_open_controls_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = RashCyan, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "CONTROL STUDIO",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${state.controlConfig.steerMode.label} • ${state.controlConfig.handedness.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = RashCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = RashCyan, modifier = Modifier.size(17.dp))
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1.06f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                difficultyCard()
                graphicsCard()
            }
            Column(
                modifier = Modifier.weight(0.94f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                calmModeCard()
                controlsCard()
            }
        }
    } else {
        difficultyCard()
        calmModeCard()
        graphicsCard()
        controlsCard()
    }
}

@Composable
private fun AudioPresetChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
        color = if (active) accent.copy(alpha = 0.20f) else RashSurfaceElevated,
        border = BorderStroke(1.dp, if (active) accent else RashBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (active) accent else TextMuted, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                color = if (active) accent else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactAudioSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    onValueChange: (Float) -> Unit,
    switchTag: String,
    sliderTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else TextMuted,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
            color = if (checked) TextPrimary else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(44.dp)
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            enabled = checked,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = RashBorder,
                disabledThumbColor = TextMuted,
                disabledActiveTrackColor = RashBorder
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag)
        )
        Text(
            text = if (checked) "${(value * 100f).toInt()}%" else "OFF",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
            color = if (checked) accent else TextMuted,
            maxLines = 1,
            modifier = Modifier.width(28.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(switchTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = RashNitroInk,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = RashVoid
            )
        )
    }
}

@Composable
private fun RashSecondaryModalButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = RashSurfaceElevated,
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, RashBorder),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
