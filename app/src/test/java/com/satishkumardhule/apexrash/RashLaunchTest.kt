package com.satishkumardhule.apexrash

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesAndNavigatesCleanly() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_3d_stage").assertExists()
        composeRule.onNodeWithTag("rash_profile_button").assertExists()
        composeRule.onNodeWithTag("rash_race_button").assertExists()
        composeRule.onNodeWithTag("rash_tracks_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tracks_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rash_garage_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("garage_3d_stage").assertExists()
        composeRule.onNodeWithTag("garage_operator_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("garage_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rash_race_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_speedometer_card").assertExists()
        composeRule.onNodeWithTag("rash_gas_button").assertExists()
        composeRule.onNodeWithTag("rash_nitro_button").assertExists()
        composeRule.onNodeWithTag("signal_left_button").performClick()
        composeRule.onNodeWithTag("signal_right_button").performClick()
        composeRule.waitForIdle()
    }
}
