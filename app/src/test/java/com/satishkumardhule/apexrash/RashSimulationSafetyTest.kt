package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.isCurrentRaceSession
import com.satishkumardhule.apexrash.rash.raceTrafficSeed
import com.satishkumardhule.apexrash.rash.safeClamp
import com.satishkumardhule.apexrash.rash.sweptCollision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashSimulationSafetyTest {
    @Test
    fun safeClampContainsNonFiniteAndOutOfRangeSimulationValues() {
        assertEquals(-1f, Float.NaN.safeClamp(-1f, 1f), 0f)
        assertEquals(-1f, Float.POSITIVE_INFINITY.safeClamp(-1f, 1f), 0f)
        assertEquals(1f, 4f.safeClamp(-1f, 1f), 0f)
        assertEquals(-2f, 0f.safeClamp(-2f, -3f), 0f)
    }

    @Test
    fun sweptCollisionDetectsCrossingsButRejectsNearMisses() {
        assertTrue(
            sweptCollision(
                prevPlayerX = -0.5f,
                nextPlayerX = 0.5f,
                prevObjectX = 0f,
                nextObjectX = 0f,
                prevRelativeZ = -8f,
                nextRelativeZ = 8f,
                halfWidth = 0.2f,
                halfDepth = 2f
            )
        )
        assertFalse(
            sweptCollision(
                prevPlayerX = 0.7f,
                nextPlayerX = 0.7f,
                prevObjectX = 0f,
                nextObjectX = 0f,
                prevRelativeZ = -8f,
                nextRelativeZ = 8f,
                halfWidth = 0.2f,
                halfDepth = 2f
            )
        )
    }

    @Test
    fun raceEpochAndTrafficSeedAreStableAndSessionScoped() {
        assertTrue(isCurrentRaceSession(12L, 12L))
        assertFalse(isCurrentRaceSession(12L, 13L))
        assertEquals(raceTrafficSeed(12L, 3), raceTrafficSeed(12L, 3))
        assertNotEquals(raceTrafficSeed(12L, 3), raceTrafficSeed(13L, 3))
        assertNotEquals(raceTrafficSeed(12L, 3), raceTrafficSeed(12L, 4))
    }

    @Test
    fun trafficCarsHoldPositionDuringLaunchCountdown() {
        val vm = RashViewModel(ApplicationProvider.getApplicationContext<Application>())
        vm.pauseLoopForTest()
        vm.startRace(0)
        val before = vm.state.value.traffic.associate { it.id to it.z }
        assertTrue(vm.state.value.countdownTimer > 0f)

        vm.stepSimulationForTest(0.032f)

        val after = vm.state.value.traffic.associate { it.id to it.z }
        assertEquals(before, after)
    }
}
