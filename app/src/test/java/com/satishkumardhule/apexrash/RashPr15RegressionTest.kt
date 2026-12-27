package com.satishkumardhule.apexrash

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashPr15RegressionTest {

    @Test
    fun indiaBillboardsAndCactiRemainRegionallyScoped() {
        val indiaTracks = RashCatalog.tracks.filter { it.worldRegion == "INDIA" }
        val nonIndiaTracks = RashCatalog.tracks.filter { it.worldRegion != "INDIA" }

        assertTrue("Expected India track coverage", indiaTracks.isNotEmpty())
        assertTrue("Expected non-India track coverage", nonIndiaTracks.isNotEmpty())

        val india = indiaTracks.first()
        assertEquals("INDIA", india.worldRegion)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
        val editor = prefs.edit().clear()
        RashCatalog.tracks.forEach { track -> editor.putInt("tr_place_${track.index}", 1) }
        editor.commit()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()

        for (track in RashCatalog.tracks) {
            vm.startRace(track.index)
            val state = vm.state.value
            assertEquals("Failed to start ${track.name}; selected=${state.selectedTrackIndex}; record=${state.trackRecords[track.index]}; cash=${state.cash}; error=${state.entryErrorMessage}", track.name, state.trackName)

            when (track.worldRegion) {
                "USA", "S.AMER", "INDIA", "AFRICA" -> Unit
                else -> {
                    assertFalse(
                        "CACTUS/saguaro hazard leaked to ${track.name}",
                        state.hazards.any { it.kind.name.contains("CACTUS") }
                    )
                }
            }

            if (track.worldRegion != "INDIA") {
                val allowedCattleRegions = setOf("INDIA", "AFRICA", "S.AMER")
                val allowedCattleCountries = setOf(
                    "BOLIVIA", "PERU", "COLOMBIA", "ARGENTINA"
                )
                assertFalse(
                    "Cattle can leak from regional livestock data on ${track.name}",
                    state.hazards.any {
                        it.kind.name.contains("CATTLE") &&
                            track.worldRegion !in allowedCattleRegions &&
                            track.country !in allowedCattleCountries
                    }
                )
            }
        }
    }

    @Test
    fun bossRaceFlagIsOnlySetForBossTrack() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("apex_rash_v1", Context.MODE_PRIVATE)
        val editor = prefs.edit().clear()
        RashCatalog.tracks.forEach { track -> editor.putInt("tr_place_${track.index}", 1) }
        editor.commit()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()

        for (track in RashCatalog.tracks) {
            vm.startRace(track.index)
            val state = vm.state.value
            assertEquals("Failed to start ${track.name}; selected=${state.selectedTrackIndex}; record=${state.trackRecords[track.index]}; cash=${state.cash}; error=${state.entryErrorMessage}", track.name, state.trackName)
            val expected = RashCatalog.isBossTrack(track.index)
            assertEquals("Boss flag mismatch for ${track.name}", expected, vm.state.value.isBossRace)
        }
    }
}
