package com.satishkumardhule.apexrash

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.satishkumardhule.apexrash.monetization.AdPlacement
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.ui.rash.RashGarageScreen
import com.satishkumardhule.apexrash.ui.rash.RashHomeScreen
import com.satishkumardhule.apexrash.ui.rash.RashOverlayHost
import com.satishkumardhule.apexrash.ui.rash.RashProfileScreen
import com.satishkumardhule.apexrash.ui.rash.RashRaceScreen
import com.satishkumardhule.apexrash.ui.rash.RashStoreScreen
import com.satishkumardhule.apexrash.ui.rash.RashTracksScreen
import com.satishkumardhule.apexrash.ui.theme.ApexRashTheme
import com.satishkumardhule.apexrash.ui.theme.RashVoid

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge()
        setContent {
            ApexRashTheme {
                val vm: RashViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(state.pendingInAppReview) {
                    if (state.pendingInAppReview) {
                        com.satishkumardhule.apexrash.growth.ReviewVelocityManager.launchPlayReviewFlow(this@MainActivity) {
                            vm.consumePendingInAppReview()
                        }
                    }
                }
                DisposableEffect(lifecycleOwner, vm) {
                    vm.bindHostActivity(this@MainActivity)
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> vm.setAppPaused(true)
                            Lifecycle.Event.ON_RESUME -> vm.setAppPaused(false)
                            else -> Unit
                        }
                    }
                    val noisyReceiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) {
                            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                                vm.onAudioBecomingNoisy()
                            }
                        }
                    }
                    ContextCompat.registerReceiver(
                        this@MainActivity,
                        noisyReceiver,
                        IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        vm.bindHostActivity(null)
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        try {
                            unregisterReceiver(noisyReceiver)
                        } catch (_: IllegalArgumentException) {
                            // Receiver was already unregistered or never registered.
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(RashVoid)) {
                    AnimatedContent(
                        targetState = state.screen,
                        transitionSpec = {
                            (fadeIn(tween(190)) + scaleIn(tween(210), initialScale = 0.985f)) togetherWith
                                fadeOut(tween(140))
                        },
                        label = "screenTransition"
                    ) { screen ->
                        when (screen) {
                            RashScreen.HOME -> RashHomeScreen(
                                state = state,
                                onRace = { vm.startRace(state.selectedTrackIndex) },
                                onOpenTracks = vm::openTracks,
                                onOpenGarage = vm::openGarage,
                                onOpenStore = vm::openStore,
                                onOpenProfile = vm::openProfile,
                                onOpenSettings = vm::openSettings,
                                onOpenControls = vm::openControls,
                                onToggleMusic = vm::toggleMusic,
                                onSelectDifficulty = vm::setDifficulty,
                                onLaunchDaily = { idx -> vm.startDailyChallenge(idx) }
                            )

                            RashScreen.TRACKS -> RashTracksScreen(
                                state = state,
                                onBack = vm::goHome,
                                onSelectTrack = { idx -> vm.startRace(idx) },
                                onSelectDifficulty = vm::setDifficulty
                            )

                            RashScreen.GARAGE -> RashGarageScreen(
                                state = state,
                                onBack = vm::goHome,
                                onSelectOrBuyOperator = vm::selectOrBuyOperator,
                                onSelectOrBuyBike = vm::selectOrBuyBike,
                                onSelectOrBuyWeapon = vm::selectOrBuyWeapon,
                                onUpgrade = vm::upgradeStat,
                                onPreviewBikeEngine = vm::previewBikeEngine,
                                onRace = { vm.startRace(state.selectedTrackIndex) }
                            )

                            RashScreen.PROFILE -> RashProfileScreen(
                                state = state,
                                onBack = vm::goHome,
                                onUpdateRiderName = vm::updateRiderName
                            )

                            RashScreen.STORE -> RashStoreScreen(
                                state = state,
                                onBack = vm::goHome,
                                onPurchaseProduct = vm::initiateStorePurchase,
                                onRestorePurchases = vm::restorePurchases,
                                onClaimDailyReward = vm::claimDailyReward,
                                onClaimMission = vm::claimDailyMission,
                                onClaimPassTier = vm::claimRoadPassTier,
                                onRequestRewardedAd = vm::requestRewardedAd,
                                onDismissDialog = vm::dismissStoreDialog,
                                onTabClick = vm::playUiTabClick
                            )

                            RashScreen.RACE -> RashRaceScreen(
                                state = state,
                                onBack = vm::togglePause,
                                onSteerDrag = vm::onSteerDrag,
                                onSteerButton = vm::setSteerButton,
                                onSteerRelease = vm::onSteerRelease,
                                onKick = vm::performKick,
                                onStrike = vm::performStrike,
                                onSetNitro = vm::setNitro,
                                onSetBrake = vm::setBrake,
                                onSetGas = vm::setGas,
                                onTogglePause = vm::togglePause,
                                onCycleCamera = vm::cycleCameraView,
                                onToggleMap = vm::toggleMinimap,
                                onJoystickMove = vm::onJoystickMove,
                                onJoystickRelease = vm::onJoystickRelease,
                                onTiltSample = vm::onTiltSample,
                                onCalibrateTiltZero = vm::calibrateTiltZero,
                                onToggleSignal = vm::toggleTurnSignal,
                                onToggleMute = vm::toggleMuteAll,
                                renderStateProvider = vm::provideRenderState,
                                directorCutAngleProvider = vm::provideDirectorCutAngle,
                                onSkipFtue = vm::skipFtueToHome,
                                onGraphicsAutoDowngraded = vm::onGraphicsAutoDowngraded
                            )
                        }
                    }

                    RashOverlayHost(
                        state = state,
                        onResume = vm::closeOverlay,
                        onRetry = { vm.startRace(state.selectedTrackIndex) },
                        onNextTrack = { idx -> vm.startRace(idx) },
                        onOpenTracks = vm::openTracks,
                        onOpenGarage = vm::openGarage,
                        onOpenProfile = vm::openProfile,
                        onGoHome = vm::goHome,
                        onOpenSettings = vm::openSettings,
                        onCloseOverlay = vm::closeOverlay,
                        onToggleSound = vm::toggleSound,
                        onToggleEngine = vm::toggleEngine,
                        onToggleMusic = vm::toggleMusic,
                        onToggleHaptics = vm::toggleHaptics,
                        onToggleCalmMode = vm::toggleCalmMode,
                        onSelectGraphicsQuality = vm::setGraphicsQuality,
                        onSelectDifficulty = vm::setDifficulty,
                        onSfxVolumeChange = vm::setSfxVolume,
                        onEngineVolumeChange = vm::setEngineVolume,
                        onMusicVolumeChange = vm::setMusicVolume,
                        onHapticIntensityChange = vm::setHapticIntensity,
                        onPreviewEngine = vm::previewActiveEngine,
                        onPreviewImpact = vm::previewImpactSfx,
                        onPreviewSiren = vm::previewSirenSfx,
                        onPreviewRadio = vm::previewRadioSfx,
                        onPreviewBullet = vm::previewBulletSfx,
                        onPreviewBusted = vm::previewBustedSfx,
                        onPreviewVictory = vm::previewVictorySfx,
                        onTabClick = vm::playUiTabClick,
                        onOpenControls = vm::openControls,
                        onSelectSteerMode = vm::setSteerMode,
                        onSelectJoystickStyle = vm::setJoystickStyle,
                        onSelectHandedness = vm::setHandedness,
                        onSteerSensitivityChange = vm::setSteerSensitivity,
                        onSteerDeadzoneChange = vm::setSteerDeadzone,
                        onControlScaleChange = vm::setControlScale,
                        onHudOpacityChange = vm::setHudOpacity,
                        onToggleRoadDrag = vm::toggleRoadDrag,
                        onToggleJoystickBrakePull = vm::toggleJoystickBrakePull,
                        onToggleInvertTilt = vm::toggleInvertTilt,
                        onTiltSample = vm::onTiltSample,
                        onCalibrateTiltZero = vm::calibrateTiltZero,
                        onAdjustSteerY = vm::adjustSteerYOffset,
                        onAdjustActionY = vm::adjustActionYOffset,
                        onApplyControlPreset = vm::applyControlPreset,
                        onResetControlDefaults = vm::resetControlDefaults,
                        onContinueEndless = vm::continueEndlessMode,
                        onRequestDoubleReward = { vm.requestRewardedAd(AdPlacement.DOUBLE_RACE_REWARD) },
                        onDismissStoreDialog = vm::dismissStoreDialog,
                        replaySnapshotProvider = vm::replayHudSnapshot,
                        onRestartReplay = vm::restartReplay,
                        onToggleReplayPause = { vm.toggleReplayPause() },
                        onCycleReplayAngle = { vm.cycleReplayAngle() },
                        exportClipProvider = { vm.directorCut.snapshotClipForExport() },
                        onReplayShared = vm::onReplayShared
                    )
                }
            }
        }
    }
}
