package com.satishkumardhule.apexrash

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.ContractKind
import com.satishkumardhule.apexrash.rash.MissionContract
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashMonetizationCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashPrefsRepository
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
class RashMonetizationAndAaaTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun storeBundlesAndVipEntitlementsGrantRewardsAndPreventDuplicateStarter() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        val initialCash = vm.state.value.cash
        val initialTokens = vm.state.value.tokens

        assertTrue(vm.purchaseStoreProduct("starter_ace"))
        assertEquals(initialTokens + 65, vm.state.value.tokens)
        assertEquals(initialCash + 4500, vm.state.value.cash)
        assertTrue(vm.state.value.starterPackPurchased)
        assertTrue("solar_gold" in vm.state.value.ownedPaintIds)
        assertEquals("solar_gold", vm.state.value.selectedPaintId)

        // One-time Starter Bundle cannot be re-purchased
        assertFalse(vm.purchaseStoreProduct("starter_ace"))

        // VIP Pro Club grants VIP, Road Pass Elite, and exclusive cosmetics
        assertTrue(vm.purchaseStoreProduct("vip_pro"))
        assertTrue(vm.state.value.vipActive)
        assertTrue(vm.state.value.roadPassVipUnlocked)
        assertTrue("apex_bloodline" in vm.state.value.ownedPaintIds)
        assertTrue("royal_gold" in vm.state.value.ownedUnderglowIds)
    }

    @Test
    fun cosmeticsPaintsUnderglowFlamesAndVanityPlateEquipAndPersist() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.setCashForTest(10_000)
        vm.setTokensForTest(60)

        assertTrue(vm.buyOrEquipPaint("obsidian"))
        assertEquals("obsidian", vm.state.value.selectedPaintId)
        assertTrue("obsidian" in vm.state.value.ownedPaintIds)

        assertTrue(vm.buyOrEquipUnderglow("neon_magenta"))
        assertEquals("neon_magenta", vm.state.value.selectedUnderglowId)

        assertTrue(vm.buyOrEquipNitroFlame("hyper_violet"))
        assertEquals("hyper_violet", vm.state.value.selectedNitroFlameId)

        vm.setVanityPlate(" turbo 99!! ")
        assertEquals("TURBO 99", vm.state.value.vanityPlateText)

        // Reload via fresh repository verifies persistence
        val repo = RashPrefsRepository(app.getSharedPreferences("apex_rash_v1", android.content.Context.MODE_PRIVATE))
        val liveOps = repo.loadLiveOps(System.currentTimeMillis() / 86_400_000L)
        assertEquals("obsidian", liveOps.selectedPaintId)
        assertEquals("neon_magenta", liveOps.selectedUnderglowId)
        assertEquals("hyper_violet", liveOps.selectedNitroFlameId)
        assertEquals("TURBO 99", liveOps.vanityPlateText)
    }

    @Test
    fun raceVictoryAwardsThreeStarsPassXpRankedRpAndDailyRewards() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()

        assertTrue(vm.claimDailyLoginReward())
        assertEquals(1, vm.state.value.loginStreakDay)
        // Same-day double claim blocked
        assertFalse(vm.claimDailyLoginReward())

        assertTrue(vm.claimDailySupplyCrate())
        assertFalse(vm.claimDailySupplyCrate())

        // Simulate 2 podium wins to reach Road Pass Tier 1 & score mastery stars
        vm.startRace(0)
        vm.triggerFinishForTest(place = 1)
        val finish1 = vm.state.value.overlay as? RashOverlay.RaceFinish
        assertNotNull(finish1)
        assertEquals(3, finish1!!.starsEarned)
        assertTrue(finish1.tokensEarned >= 6)
        assertTrue(vm.state.value.rankedRating > 0)
        assertTrue(vm.state.value.totalTrackStars >= 3)

        // Sponsor 2x prize claim works once per race finish
        val cashBeforeDouble = vm.state.value.cash
        assertTrue(vm.claimPostRaceDoubleCash())
        assertEquals(cashBeforeDouble + finish1.prizeCash, vm.state.value.cash)
        assertFalse(vm.claimPostRaceDoubleCash())

        // Second finish pushes Pass XP >= 140 (Tier 1)
        vm.setContractsForTest(
            listOf(
                MissionContract(ContractKind.RACE_WINS, progress = 1, claimed = false),
                MissionContract(ContractKind.NEAR_MISS, progress = 14, claimed = false),
                MissionContract(ContractKind.BAIT_TRAP, progress = 0, claimed = false)
            )
        )
        vm.startRace(0)
        vm.triggerFinishForTest(place = 1)
        assertTrue(RashMonetizationCatalog.currentPassTier(vm.state.value.roadPassXp) >= 1)
        assertTrue(vm.claimPassReward(tier = 1, vipTrack = false))

        // Claim completed RACE_WINS & NEAR_MISS contracts
        val tokensBeforeClaim = vm.state.value.tokens
        assertTrue(vm.claimContract(ContractKind.RACE_WINS))
        assertFalse(vm.claimContract(ContractKind.RACE_WINS)) // no double claim
        assertTrue(vm.claimContract(ContractKind.NEAR_MISS))
        assertEquals(
            tokensBeforeClaim + ContractKind.RACE_WINS.rewardTokens + ContractKind.NEAR_MISS.rewardTokens,
            vm.state.value.tokens
        )
    }

    @Test
    fun bossTrackSpawnsBossOpponentAndAwardsBossCrowns() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        val bossTrackIdx = RashCatalog.bossTrackIndices.first()
        vm.startRace(bossTrackIdx)

        val st = vm.state.value
        assertTrue(st.isBossRace)
        assertEquals(RashCatalog.bossNameFor(RashCatalog.trackByIndex(bossTrackIdx).worldRegion), st.bossName)
        assertTrue(st.rivals.any { it.isBoss })

        val tokensBefore = st.tokens
        vm.triggerFinishForTest(place = 1)
        val ov = vm.state.value.overlay as RashOverlay.RaceFinish
        assertTrue(ov.bossDefeated)
        assertTrue(ov.tokensEarned >= 10)
        assertTrue(vm.state.value.tokens >= tokensBefore + 10)
    }

    @Test
    fun dailyFeaturedBountyLaunchesAndEmergencyRepairRevivesFromFail() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.setTokensForTest(20)

        vm.startDailyFeaturedRace()
        assertTrue(vm.state.value.isDailyFeaturedRace)

        // Trigger WRECKED fail overlay safely by forcing Fail via crash/finishFail path or testing VIP free repair after purchasing VIP
        vm.purchaseStoreProduct("vip_pro")
        vm.startRace(0)
        vm.triggerFailForTest("WRECKED")
        val failOv = vm.state.value.overlay as? RashOverlay.RaceFail
        assertNotNull(failOv)
        assertTrue(failOv!!.canContinueFreeVip)

        val tokensBeforeFreeRevive = vm.state.value.tokens
        assertTrue(vm.continueRaceWithEmergencyRepair())
        assertEquals(RashOverlay.None, vm.state.value.overlay)
        assertEquals(vm.state.value.playerMaxHp, vm.state.value.playerHp)
        assertEquals(1, vm.state.value.continuesUsedThisRace)
        // Free VIP daily repair spent 0 Crowns
        assertEquals(tokensBeforeFreeRevive, vm.state.value.tokens)

        // Second fail on same day costs REPAIR_CONTINUE_TOKENS
        vm.triggerFailForTest("BUSTED")
        assertTrue(vm.continueRaceWithEmergencyRepair())
        assertEquals(tokensBeforeFreeRevive - RashMonetizationCatalog.REPAIR_CONTINUE_TOKENS, vm.state.value.tokens)
    }

    @Test
    fun composeUiOpensLiveOpsModalsAndGarageCustomTab() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_3d_stage").assertExists()

        // Store modal
        composeRule.onNodeWithTag("home_store_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("store_modal").assertExists()
        composeRule.onNodeWithTag("store_close_button").performClick()
        composeRule.waitForIdle()

        // Road Pass modal
        composeRule.onNodeWithTag("home_pass_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roadpass_modal").assertExists()
        composeRule.onNodeWithTag("roadpass_close_button").performClick()
        composeRule.waitForIdle()

        // Contracts modal
        composeRule.onNodeWithTag("home_contracts_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("contracts_modal").assertExists()
        composeRule.onNodeWithTag("contracts_close_button").performClick()
        composeRule.waitForIdle()

        // Daily Calendar modal
        composeRule.onNodeWithTag("home_daily_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_calendar_modal").assertExists()
        composeRule.onNodeWithTag("daily_close_button").performClick()
        composeRule.waitForIdle()

        // Garage CUSTOM tab + vanity plate
        composeRule.onNodeWithTag("rash_garage_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("garage_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("garage_custom_body").assertExists()
        composeRule.onNodeWithTag("garage_plate_input").performTextReplacement("APEX 99")
        composeRule.onNodeWithTag("garage_plate_save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("garage_back_button").performClick()
        composeRule.waitForIdle()

        // Race launches with RAM button + FTUE Coach
        composeRule.onNodeWithTag("rash_race_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("race_ram_button").assertExists()
    }
}
