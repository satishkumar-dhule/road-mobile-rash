package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.RouteBranch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashMultiPathTest {

    @Test
    fun all56TracksHaveValidNonOverlappingMultiPathForks() {
        val tracks = RashCatalog.tracks
        assertEquals(56, tracks.size)

        for (track in tracks) {
            val forks = RashCatalog.buildForks(track)
            assertEquals("Fork count mismatch on ${track.name}", track.forkCount, forks.size)
            assertTrue("Expected 2..4 forks on ${track.name}", forks.size in 2..4)
            assertEquals(1 shl track.forkCount, track.routeComboCount)
            assertTrue("Route combos should be 4..16", track.routeComboCount in 4..16)

            var prevEnd = 0f
            for (i in forks.indices) {
                val f = forks[i]
                assertEquals(i, f.index)
                assertTrue("Fork ${f.junctionName} must start after previous end ($prevEnd vs ${f.startZ})", f.startZ > prevEnd + 40f)
                assertTrue("commitZ must be > startZ", f.commitZ > f.startZ + 10f)
                assertTrue("endZ must be > commitZ + 100f", f.endZ > f.commitZ + 100f)
                assertTrue("Fork must converge before finish (${f.endZ} < ${track.lengthMeters})", f.endZ < track.lengthMeters - 120f)

                assertEquals(RouteBranch.LEFT, f.left.branch)
                assertEquals(RouteBranch.RIGHT, f.right.branch)
                assertNotEquals(
                    "Branches at ${f.junctionName} should have distinct names",
                    f.left.name,
                    f.right.name
                )
                assertTrue(
                    "At least one branch on ${f.junctionName} should offer a different lengthFactor",
                    kotlin.math.abs(f.left.lengthFactor - f.right.lengthFactor) > 0.01f
                )
                prevEnd = f.endZ
            }
        }
    }

    @Test
    fun steeringLeftVsRightAtForkLocksDifferentBranchesAndConvergesToMain() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        fun runForkChoice(steerDir: Float): Triple<RouteBranch, Float, Int> {
            val vm = RashViewModel(app)
            vm.pauseLoopForTest()
            vm.equipForTest(bikeId = 8, weapon = RashWeapon.PIPE, armorLvl = 5, nitroLvl = 5)
            vm.startRace(0)
            // Isolate lane steering/branch commitment from randomized traffic and hazards.
            vm.disableRaceActorsForTest()

            val fork0 = vm.state.value.forks.first()
            var lockedBranch = RouteBranch.MAIN
            var zAfterWindow = 0f
            var sawMainAfterMerge = false
            var stepsPostCommit = 0

            // Fast-forward countdown & approach fork0
            vm.setNitro(true)
            for (step in 0 until 2000) {
                val s = vm.state.value
                if (s.overlay is RashOverlay.RaceFinish || s.overlay is RashOverlay.RaceFail) break

                // Steer cleanly toward requested branch during the approach window
                if (s.playerZ in (fork0.startZ - 90f)..(fork0.commitZ + 8f) && s.activeBranch == RouteBranch.MAIN) {
                    vm.setSteerButton(steerDir)
                } else {
                    vm.setSteerButton(0f)
                }

                vm.stepSimulationForTest(0.032f)
                val updated = vm.state.value

                if (updated.activeBranch != RouteBranch.MAIN && updated.activeForkIndex == 0 && lockedBranch == RouteBranch.MAIN) {
                    lockedBranch = updated.activeBranch
                }
                if (lockedBranch != RouteBranch.MAIN && updated.playerZ <= fork0.endZ) {
                    stepsPostCommit++
                    if (stepsPostCommit == 180) {
                        zAfterWindow = updated.playerZ
                    }
                }
                if (lockedBranch != RouteBranch.MAIN && updated.playerZ > fork0.endZ + 5f && updated.activeBranch == RouteBranch.MAIN) {
                    sawMainAfterMerge = true
                    break
                }
            }

            assertTrue("Expected rider to converge back to MAIN after fork 0 endZ", sawMainAfterMerge)
            return Triple(lockedBranch, zAfterWindow, vm.state.value.shortcutsTaken)
        }

        val leftResult = runForkChoice(-1f)
        val rightResult = runForkChoice(1f)

        assertEquals("Steering left must commit to LEFT branch", RouteBranch.LEFT, leftResult.first)
        assertEquals("Steering right must commit to RIGHT branch", RouteBranch.RIGHT, rightResult.first)
        assertTrue(
            "Either left or right branch must credit a shortcut taken",
            leftResult.third >= 1 || rightResult.third >= 1
        )
    }

    @Test
    fun rivalsSplitAcrossBranchesInsideForkAndHazardsAreBranchTagged() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(2) // Tier 2 track (3 forks, 8 routes)

        val fork0 = vm.state.value.forks.first()
        var sawLeftRival = false
        var sawRightRival = false
        var sawUpcomingForkBanner = false
        var sawBranchHazard = false

        vm.setNitro(true)
        for (step in 0 until 1500) {
            vm.stepSimulationForTest(0.032f)
            val s = vm.state.value
            if (s.upcomingFork != null) {
                sawUpcomingForkBanner = true
            }
            if (s.hazards.any {
                    it.z in fork0.commitZ..fork0.endZ &&
                        (it.branch == RouteBranch.LEFT || it.branch == RouteBranch.RIGHT)
                }
            ) {
                sawBranchHazard = true
            }
            for (r in s.rivals) {
                if (r.z in (fork0.commitZ + 15f)..(fork0.endZ - 15f)) {
                    if (r.branch == RouteBranch.LEFT) sawLeftRival = true
                    if (r.branch == RouteBranch.RIGHT) sawRightRival = true
                }
            }
            if (sawLeftRival && sawRightRival && sawBranchHazard && s.playerZ > fork0.endZ) break
        }

        assertTrue("Expected upcomingFork HUD banner when approaching junction", sawUpcomingForkBanner)
        assertTrue("Expected some rivals to take LEFT branch", sawLeftRival)
        assertTrue("Expected some rivals to take RIGHT branch", sawRightRival)
        assertTrue("Expected branch-specific hazards generated on LEFT or RIGHT corridors", sawBranchHazard)
    }
}
