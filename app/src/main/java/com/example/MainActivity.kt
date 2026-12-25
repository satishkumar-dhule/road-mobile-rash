package com.example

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rash.RashScreen
import com.example.rash.RashViewModel
import com.example.ui.rash.RashGarageScreen
import com.example.ui.rash.RashHomeScreen
import com.example.ui.rash.RashOverlayHost
import com.example.ui.rash.RashProfileScreen
import com.example.ui.rash.RashRaceScreen
import com.example.ui.rash.RashTracksScreen
import com.example.ui.theme.ApexRashTheme
import com.example.ui.theme.RashVoid

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApexRashTheme {
                val vm: RashViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()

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
                                onOpenProfile = vm::openProfile,
                                onOpenSettings = vm::openSettings,
                                onOpenControls = vm::openControls
                            )

                            RashScreen.TRACKS -> RashTracksScreen(
                                state = state,
                                onBack = vm::goHome,
                                onSelectTrack = { idx -> vm.startRace(idx) }
                            )

                            RashScreen.GARAGE -> RashGarageScreen(
                                state = state,
                                onBack = vm::goHome,
                                onSelectOrBuyOperator = vm::selectOrBuyOperator,
                                onSelectOrBuyBike = vm::selectOrBuyBike,
                                onSelectOrBuyWeapon = vm::selectOrBuyWeapon,
                                onUpgrade = vm::upgradeStat
                            )

                            RashScreen.PROFILE -> RashProfileScreen(
                                state = state,
                                onBack = vm::goHome,
                                onReinstateLicense = vm::reinstateLicense,
                                onUpdateRiderName = vm::updateRiderName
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
                                onTogglePause = vm::togglePause,
                                onCycleCamera = vm::cycleCameraView,
                                onToggleMap = vm::toggleMinimap,
                                onJoystickMove = vm::onJoystickMove,
                                onJoystickRelease = vm::onJoystickRelease,
                                onTiltSample = vm::onTiltSample,
                                onCalibrateTiltZero = vm::calibrateTiltZero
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
                        onToggleHaptics = vm::toggleHaptics,
                        onToggleCalmMode = vm::toggleCalmMode,
                        onSfxVolumeChange = vm::setSfxVolume,
                        onHapticIntensityChange = vm::setHapticIntensity,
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
                        onResetControlDefaults = vm::resetControlDefaults
                    )
                }
            }
        }
    }
}
