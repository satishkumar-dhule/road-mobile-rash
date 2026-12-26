package com.satishkumardhule.apexrash

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashStoryLicenseTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bustedIllustrationExistsAndConfiscatesLicenseToUnlockIllegalCashRaces() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val bustedResId = app.resources.getIdentifier("img_busted_scene", "drawable", app.packageName)
        assertTrue("Missing img_busted_scene drawable", bustedResId != 0)

        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.setCashForTest(500)

        // Start Track 0 legally -> get BUSTED -> license confiscated + bail deducted
        vm.startRace(0)
        assertFalse(vm.state.value.isIllegalRace)
        assertEquals(0, vm.state.value.entryFeePaid)

        for (i in 0 until 75) vm.stepSimulationForTest(0.032f)
        vm.triggerBustForTest()

        val bustedOverlay = vm.state.value.overlay as? RashOverlay.RaceFail
        assertNotNull("Expected RaceFail overlay on bust", bustedOverlay)
        assertEquals("BUSTED", bustedOverlay!!.reason)
        assertTrue("Bail fine should be deducted when busted", bustedOverlay.stats.bailOrFinePaid > 0)
        assertTrue("License should flip to CONFISCATED on bust", bustedOverlay.stats.licenseJustConfiscated)
        assertEquals(RashLicenseStatus.CONFISCATED, vm.state.value.riderProfile.licenseStatus)
        assertEquals(1, vm.state.value.riderProfile.totalArrests)
        assertTrue("Activity log should record bust", vm.state.value.riderProfile.recentActivityLog.any { it.contains("BUSTED") })

        // Verify profile & confiscated status persist across fresh ViewModel
        val reloaded = RashViewModel(app)
        reloaded.pauseLoopForTest()
        assertEquals(RashLicenseStatus.CONFISCATED, reloaded.state.value.riderProfile.licenseStatus)
        assertEquals(1, reloaded.state.value.riderProfile.totalArrests)

        // Insufficient cash blocks illegal Tier-2 entry (index 2 = $195)
        reloaded.setCashForTest(50)
        reloaded.startRace(2)
        assertNotNull("Insufficient cash must block high-tier illegal race", reloaded.state.value.entryErrorMessage)
        assertEquals(RashScreen.HOME, reloaded.state.value.screen)

        // Sufficient cash ($500) lets player pay upfront ($195) to enter ILLEGAL race
        reloaded.setCashForTest(500)
        reloaded.startRace(2)
        assertEquals(RashScreen.RACE, reloaded.state.value.screen)
        assertTrue("Confiscated license must flag next race as ILLEGAL", reloaded.state.value.isIllegalRace)
        assertEquals(195, reloaded.state.value.entryFeePaid)
        assertEquals(305, reloaded.state.value.cash)
        assertTrue("Illegal heat starts with police alerted", reloaded.state.value.copHeat > 0.1f)

        // Win illegal race -> check detailed end-of-race stats + black-market payout + profile counters
        for (i in 0 until 85) reloaded.stepSimulationForTest(0.032f)
        reloaded.triggerFinishForTest(place = 1)
        val finish = reloaded.state.value.overlay as? RashOverlay.RaceFinish
        assertNotNull("Expected RaceFinish overlay", finish)
        assertTrue("Illegal race stats should record illegal flag", finish!!.stats.wasIllegalRace)
        assertTrue("Illegal race should award +35% black-market bonus", finish.stats.illegalBonusCash > 0)
        assertTrue("Storyline dispatch should be populated", finish.stats.storyDispatch.isNotBlank())
        assertEquals(1, reloaded.state.value.riderProfile.illegalRacesWon)
        assertEquals(1, reloaded.state.value.riderProfile.totalWins)

        // Reinstate license with cash in Profile -> restores VALID street-legal status
        reloaded.setCashForTest(2000)
        reloaded.reinstateLicense()
        assertEquals(RashLicenseStatus.VALID, reloaded.state.value.riderProfile.licenseStatus)
        assertEquals(0, reloaded.state.value.riderProfile.licensePoints)
    }

    @Test
    fun homeOpensRiderProfileWithLicenseStorylineAndCareerStats() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rash_profile_quick_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rider_license_card").assertExists()
        composeRule.onNodeWithTag("storyline_chapter_card").assertExists()
        composeRule.onNodeWithTag("career_stats_grid").assertExists()
        composeRule.onNodeWithTag("rap_sheet_list").assertExists()

        composeRule.onNodeWithTag("profile_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rash_race_button").assertExists()
    }
}
