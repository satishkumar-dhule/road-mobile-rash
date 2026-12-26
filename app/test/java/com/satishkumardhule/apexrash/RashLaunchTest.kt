package com.satishkumardhule.apexrash

import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        composeRule.onNodeWithTag("home_operator_badge").assertExists()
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
        composeRule.onNodeWithTag("race_operator_pill").assertExists()
        composeRule.onNodeWithTag("rash_kick_button").assertExists()
        composeRule.onNodeWithTag("rash_kick_button").performClick()
        composeRule.onNodeWithTag("rash_strike_button").performClick()
        composeRule.waitForIdle()
    }
}
