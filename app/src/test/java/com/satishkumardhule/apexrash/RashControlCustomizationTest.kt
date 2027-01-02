package com.satishkumardhule.apexrash

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land")
class RashControlCustomizationTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun joystickResponseCurveDeadzoneBrakePullTiltAndPersistenceWorkEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()

        // 1. Deadzone & progressive sensitivity curve
        assertEquals(0f, vm.applySteerResponseCurve(0.05f, deadzone = 0.08f, sensitivity = 1.0f), 0.0001f)
        val half = vm.applySteerResponseCurve(0.55f, deadzone = 0.08f, sensitivity = 1.0f)
        val high = vm.applySteerResponseCurve(0.55f, deadzone = 0.08f, sensitivity = 1.4f)
        assertTrue("High sensitivity should amplify non-zero steer output", high > half)

        // 2. Joystick steering + pull-down brake
        vm.startRace(0)
        for (i in 0 until 70) vm.stepSimulationForTest(0.032f)
        vm.onJoystickMove(0.75f, 0.0f)
        for (i in 0 until 15) vm.stepSimulationForTest(0.032f)
        assertTrue("Analog right stick should lean rider right", vm.state.value.playerLean > 0.2f)
        assertFalse("Horizontal stick must not brake", vm.state.value.isBraking)

        vm.onJoystickMove(0.05f, 0.88f)
        assertTrue("Pulling joystick straight down should engage brake when enabled", vm.state.value.isBraking)
        vm.onJoystickRelease()
        assertFalse("Releasing joystick clears brake", vm.state.value.isBraking)

        // 3. Tilt zero calibration & presets
        vm.applyControlPreset(RashControlPreset.GYRO_TILT)
        assertEquals(RashSteerMode.TILT, vm.state.value.controlConfig.steerMode)
        vm.onTiltSample(12f)
        vm.calibrateTiltZero()
        assertEquals(12f, vm.state.value.controlConfig.tiltZeroOffsetDeg, 0.01f)

        // 4. Custom settings persist across fresh ViewModel instance
        vm.setSteerMode(RashSteerMode.JOYSTICK)
        vm.setJoystickStyle(RashJoystickStyle.FIXED)
        vm.setHandedness(RashHandedness.LEFT_HANDED)
        vm.setControlScale(1.15f)
        vm.setHudOpacity(0.72f)
        vm.adjustSteerYOffset(-8f)

        val reloaded = RashViewModel(app)
        reloaded.pauseLoopForTest()
        val cfg = reloaded.state.value.controlConfig
        assertEquals(RashSteerMode.JOYSTICK, cfg.steerMode)
        assertEquals(RashJoystickStyle.FIXED, cfg.joystickStyle)
        assertEquals(RashHandedness.LEFT_HANDED, cfg.handedness)
        assertEquals(1.15f, cfg.controlScale, 0.01f)
        assertEquals(0.72f, cfg.hudOpacity, 0.01f)
        assertEquals(-8f, cfg.steerYOffsetDp, 0.01f)

        // 5. Return navigation from Controls back to Paused/Settings
        reloaded.togglePause()
        assertEquals(RashOverlay.Paused, reloaded.state.value.overlay)
        reloaded.openControls()
        assertEquals(RashOverlay.Controls, reloaded.state.value.overlay)
        reloaded.closeOverlay()
        assertEquals(RashOverlay.Paused, reloaded.state.value.overlay)

        reloaded.resetControlDefaults()
    }

    @Test
    fun controlsStudioSwitchesBetweenJoystickAndSteerPadsInRaceHud() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("ftue_completed", true)
            .commit()

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitForIdle()
            // Open Control Studio directly from Home top bar
            composeRule.onNodeWithTag("rash_controls_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("controls_preview_sandbox").assertExists()

            // Switch to Arcade Dual Pads -> start race -> confirm dual pads exist
            composeRule.onNodeWithTag("steer_mode_buttons").performClick()
            composeRule.onNodeWithTag("ctrl_done_button").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("rash_race_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("rash_steer_left").assertExists()
            composeRule.onNodeWithTag("rash_steer_right").assertExists()

            // Pause -> Controls -> Switch to Analog Joystick -> Resume -> confirm joystick exists
            composeRule.onNodeWithTag("rash_pause_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("pause_controls_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("steer_mode_joystick").performClick()
            composeRule.onNodeWithTag("ctrl_done_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("rash_resume_button").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("rash_analog_joystick").assertExists()
        }
    }
}
