package com.satishkumardhule.apexrash

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.growth.FunnelEvent
import com.satishkumardhule.apexrash.growth.HighwayLeaderboard
import com.satishkumardhule.apexrash.growth.LocalAnalyticsGateway
import com.satishkumardhule.apexrash.growth.PlayGamesCatalog
import com.satishkumardhule.apexrash.growth.PlayerCareerStats
import com.satishkumardhule.apexrash.growth.ReviewVelocityManager
import com.satishkumardhule.apexrash.rash.AdaptiveFrameMonitor
import com.satishkumardhule.apexrash.rash.DailyChallengeEngine
import com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier
import com.satishkumardhule.apexrash.rash.FtueController
import com.satishkumardhule.apexrash.rash.FtueStep
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.SignalDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionReleaseReadinessTest {

    @Test
    fun reviewVelocityEnforcesPeakSatisfactionAndThirtyDayCooldown() {
        val now = 1_800_000_000_000L
        assertFalse(ReviewVelocityManager.shouldRequestReview(0, 0, 0L, now, justLostOrCrashed = false))
        assertFalse(ReviewVelocityManager.shouldRequestReview(3, 2, 0L, now, justLostOrCrashed = true))
        assertTrue(ReviewVelocityManager.shouldRequestReview(2, 0, 0L, now, justLostOrCrashed = false))
        assertTrue(ReviewVelocityManager.shouldRequestReview(0, 1, 0L, now, justLostOrCrashed = false))

        // Inside 30-day cooldown -> suppressed
        val tenDaysAgo = now - (10L * 24L * 60L * 60L * 1000L)
        assertFalse(ReviewVelocityManager.shouldRequestReview(5, 3, tenDaysAgo, now, justLostOrCrashed = false))

        // Past 30-day cooldown -> allowed
        val thirtyOneDaysAgo = now - (31L * 24L * 60L * 60L * 1000L)
        assertTrue(ReviewVelocityManager.shouldRequestReview(5, 3, thirtyOneDaysAgo, now, justLostOrCrashed = false))
    }

    @Test
    fun analyticsLogsAllCoreFunnelEventsCleanly() {
        val gw = LocalAnalyticsGateway()
        gw.log(FunnelEvent.FtueStart)
        gw.log(FunnelEvent.FtueFirstBaitComplete)
        gw.log(FunnelEvent.RaceStart(trackId = 0, isDaily = true))
        gw.log(FunnelEvent.RaceComplete(trackId = 0, place = 1, baited = 3, takedowns = 2))
        gw.log(FunnelEvent.ReplayShared("POLICE_TAKEDOWN"))
        gw.log(FunnelEvent.DailyMissionClaimed("bait_3"))
        gw.log(FunnelEvent.GraphicsTierAutoDowngrade("ULTRA", "HIGH", 27.4f))

        val names = gw.recentEvents().map { it.name }
        assertEquals(7, names.size)
        assertTrue(names.contains("ftue_start"))
        assertTrue(names.contains("ftue_first_bait_complete"))
        assertTrue(names.contains("replay_shared"))
        assertTrue(names.contains("graphics_tier_auto_downgrade"))
    }

    @Test
    fun playGamesCatalogHasThreeLeaderboardsAndSixteenAchievements() {
        assertEquals(3, HighwayLeaderboard.entries.size)
        val fresh = PlayGamesCatalog.evaluateAchievements(PlayerCareerStats())
        assertTrue(fresh.size >= 15)
        assertTrue(fresh.none { it.unlocked })

        val vet = PlayGamesCatalog.evaluateAchievements(
            PlayerCareerStats(
                totalWins = 12,
                totalBaits = 55,
                totalTakedowns = 30,
                totalExitsCleared = 8,
                totalNearMisses = 40,
                bestSpeedMph = 188,
                maxHeatEvaded = 3,
                garageUpgrades = 4,
                dailyChallengesDone = 5,
                clipsShared = 2,
                loginStreakDays = 7
            )
        )
        assertTrue(vet.all { it.unlocked })
    }

    @Test
    fun dailyChallengeIsDeterministicPerDayAndVariesAcrossDays() {
        val d1a = DailyChallengeEngine.buildForDay(20_500L)
        val d1b = DailyChallengeEngine.buildForDay(20_500L)
        assertEquals(d1a.trackIndex, d1b.trackIndex)
        assertEquals(d1a.parScore, d1b.parScore)

        val uniqueTracks = (20_500L until 20_510L).map { DailyChallengeEngine.buildForDay(it).trackIndex }.toSet()
        assertTrue("Expected daily seed to span multiple circuits", uniqueTracks.size >= 5)

        val score = DailyChallengeEngine.computeRunScore(160, baitedCount = 3, exitsCleared = 2, takedowns = 1, finishedFirst = true)
        assertTrue(score > d1a.parScore)
    }

    @Test
    fun ftueProgressesThroughAllFourBeatsAndGrantsBonusOnce() {
        val ftue = FtueController(initiallyCompleted = false)
        assertEquals(FtueStep.STEER, ftue.step)
        ftue.onSteerInput()
        assertEquals(FtueStep.SIGNAL_BAIT, ftue.step)
        ftue.onSignalTapped()
        assertEquals(FtueStep.EXIT_CUT, ftue.step)
        ftue.onExitCutOrBaitLanded()
        assertEquals(FtueStep.NITRO_ESCAPE, ftue.step)
        ftue.onNitroOrPoliceEscape()
        assertTrue(ftue.isCompleted)
        assertEquals(FtueController.FTUE_BONUS_CASH, ftue.consumeCompletionReward())
        assertEquals(0, ftue.consumeCompletionReward())
    }

    @Test
    fun adaptiveFrameMonitorDowngradesOnlyAfterThreeSlowWindows() {
        val monitor = AdaptiveFrameMonitor(initialTier = EffectiveGraphicsTier.ULTRA)
        // 60 fps healthy window -> stays ULTRA
        repeat(180) { assertNull(monitor.recordFrameMs(16.2f)) }
        assertEquals(EffectiveGraphicsTier.ULTRA, monitor.currentTier)

        // 2 slow windows -> still ULTRA
        repeat(120) { assertNull(monitor.recordFrameMs(28.5f)) }
        assertEquals(EffectiveGraphicsTier.ULTRA, monitor.currentTier)

        // 3rd slow window triggers downgrade ULTRA -> HIGH
        var ev: AdaptiveFrameMonitor.DowngradeEvent? = null
        repeat(60) { monitor.recordFrameMs(29.0f)?.let { ev = it } }
        assertNotNull(ev)
        assertEquals(EffectiveGraphicsTier.ULTRA, ev?.fromTier)
        assertEquals(EffectiveGraphicsTier.HIGH, ev?.toTier)
        assertEquals(EffectiveGraphicsTier.HIGH, monitor.currentTier)

        // Another 3 slow windows downgrade HIGH -> BALANCED, then hold at BALANCED
        var ev2: AdaptiveFrameMonitor.DowngradeEvent? = null
        repeat(180) { monitor.recordFrameMs(31.0f)?.let { ev2 = it } }
        assertEquals(EffectiveGraphicsTier.BALANCED, ev2?.toTier)
        repeat(240) { assertNull(monitor.recordFrameMs(35.0f)) }
        assertEquals(EffectiveGraphicsTier.BALANCED, monitor.currentTier)
    }

    @Test
    fun freshViewModelStartsFtueAndPersistsCompletionAcrossRestarts() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("apex_rash_monetization_v1", Context.MODE_PRIVATE).edit().clear().commit()

        val vm = RashViewModel(app)
        vm.pauseLoopForTest()

        assertEquals(RashScreen.RACE, vm.state.value.screen)
        assertTrue(vm.state.value.isFtueActive)
        assertEquals(FtueStep.STEER, vm.state.value.ftueStep)
        assertNotNull(vm.state.value.dailyChallenge)
        assertEquals(16, vm.state.value.achievements.size)
        assertTrue(vm.recentAnalyticsEventsForTest().any { it.name == "ftue_start" })

        vm.setSteerButton(1f)
        assertEquals(FtueStep.SIGNAL_BAIT, vm.state.value.ftueStep)
        vm.toggleTurnSignal(SignalDirection.RIGHT)
        assertEquals(FtueStep.EXIT_CUT, vm.state.value.ftueStep)

        // Skip finishes persistence cleanly and a second ViewModel boots straight into HOME
        vm.skipFtueToHome()
        assertFalse(vm.state.value.isFtueActive)
        assertEquals(RashScreen.HOME, vm.state.value.screen)

        val reloaded = RashViewModel(app)
        reloaded.pauseLoopForTest()
        assertEquals(RashScreen.HOME, reloaded.state.value.screen)
        assertFalse(reloaded.state.value.isFtueActive)
    }

    @Test
    fun dailyChallengeLaunchAndGarageUpgradeReviewTriggerWorkEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putBoolean("ftue_completed", true)
            .commit()

        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.setCashForTest(10_000)

        vm.upgradeStat("engine")
        assertTrue("First garage upgrade should queue peak-satisfaction review flow", vm.state.value.pendingInAppReview)
        assertTrue(vm.state.value.achievements.first { it.id == "ach_tuner" }.unlocked)
        vm.consumePendingInAppReview()
        assertFalse(vm.state.value.pendingInAppReview)

        val dailyIdx = vm.state.value.dailyChallenge!!.trackIndex
        vm.startDailyChallenge(dailyIdx)
        assertEquals(RashScreen.RACE, vm.state.value.screen)
        assertTrue(vm.state.value.isDailyChallengeRun)
        assertTrue(vm.recentAnalyticsEventsForTest().any { it.name == "race_start" })
    }
}
