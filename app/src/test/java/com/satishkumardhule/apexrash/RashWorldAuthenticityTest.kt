package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.FloraStyle
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RashRegionPacks
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.toPropKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashWorldAuthenticityTest {

    @Test
    fun verifyExactLhtAndRhtAssignmentsAcrossAll56Tracks() {
        val tracks = RashCatalog.tracks
        assertEquals("Expected 56 total world circuits", 56, tracks.size)

        val lhtTracks = tracks.filter { it.isLeftHandTraffic }
        val rhtTracks = tracks.filter { !it.isLeftHandTraffic }

        assertEquals("Expected 24 LHT circuits", 24, lhtTracks.size)
        assertEquals("Expected 32 RHT circuits", 32, rhtTracks.size)

        // Spot-check critical real-world edge case: Hong Kong (LHT) vs Mainland China (RHT)
        val hk = tracks.first { it.regionLabel == "HONG KONG" }
        val zhangjiajie = tracks.first { it.name == "ZHANGJIAJIE CLIFFS" }
        assertTrue("Hong Kong must be LHT", hk.isLeftHandTraffic)
        assertFalse("Mainland China (Zhangjiajie) must be RHT", zhangjiajie.isLeftHandTraffic)

        // Spot-check India, Japan, UK, Australia, NZ, Thailand, Indonesia, S. Africa, Tanzania, Namibia
        for (country in listOf("INDIA", "UK", "JAPAN", "AUSTRALIA", "NEW ZEALAND", "THAILAND", "INDONESIA", "S. AFRICA", "TANZANIA", "NAMIBIA")) {
            val matching = tracks.filter { it.country == country }
            assertTrue("Expected at least one track for $country", matching.isNotEmpty())
            assertTrue("All $country tracks must be LHT", matching.all { it.isLeftHandTraffic })
        }

        // Spot-check RHT countries
        for (country in listOf("USA", "ITALY", "GERMANY", "FRANCE", "SPAIN", "NORWAY", "ROMANIA", "S. KOREA", "TAIWAN", "MONGOLIA", "BRAZIL", "BOLIVIA", "CHILE", "ARGENTINA", "PERU", "COLOMBIA", "MOROCCO", "UAE", "EGYPT", "JORDAN", "VIETNAM")) {
            val matching = tracks.filter { it.country == country }
            assertTrue("Expected at least one track for $country", matching.isNotEmpty())
            assertTrue("All $country tracks must be RHT", matching.all { !it.isLeftHandTraffic })
        }
    }

    @Test
    fun verifySpeedAndDistanceUnitsAcrossAll56Tracks() {
        for (track in RashCatalog.tracks) {
            val shouldUseMph = track.country == "USA" || track.country == "UK"
            assertEquals("Speed unit mismatch on ${track.name}", shouldUseMph, track.usesMph)
            assertEquals(if (shouldUseMph) "MPH" else "KM/H", track.speedUnitLabel)
            if (shouldUseMph) {
                assertEquals(100, track.displaySpeed(100f))
                assertTrue(track.displayDistanceLabel(4000f).endsWith("MI"))
            } else {
                assertEquals(160, track.displaySpeed(100f))
                assertTrue(track.displayDistanceLabel(4000f).endsWith("KM"))
            }
        }
    }

    @Test
    fun verifyCenterlinesAndRegionalSceneryPropsAcrossAll56Tracks() {
        for (track in RashCatalog.tracks) {
            val segs = RashCatalog.buildSegments(track)
            assertTrue("Segments must exist for ${track.name}", segs.size > 300)

            val allProps = segs.flatMap { listOf(it.leftProp, it.rightProp) }.toSet()
            if (track.isUrban) {
                val hasCity = allProps.any {
                    it == RashPropKind.SKYSCRAPER_GLASS ||
                        it == RashPropKind.SKYSCRAPER_TOWER ||
                        it == RashPropKind.BUILDING_COMMERCIAL ||
                        it == RashPropKind.BUILDING_NEON
                }
                assertTrue("Urban track ${track.name} must spawn city buildings", hasCity)
            }
            if (track.isDesert && !track.isUrban) {
                val hasDesert = allProps.any {
                    it == RashPropKind.CACTUS || it == RashPropKind.BUTTE || it == RashPropKind.ROCK
                }
                assertTrue("Desert track ${track.name} must spawn desert props", hasDesert)
            }
            if (track.isTropical) {
                val pack = RashRegionPacks.forTrack(track)
                val hasRegionalFlora = listOf(pack.floraLeft, pack.floraRight)
                    .filter { it != FloraStyle.NONE }
                    .any { it.toPropKind() in allProps }
                assertTrue("Tropical track ${track.name} must spawn its regional pack flora", hasRegionalFlora)
            }
        }
        assertTrue(RashCatalog.tracks.first { it.country == "GERMANY" }.usesWhiteCenterline)
        assertTrue(RashCatalog.tracks.first { it.country == "JAPAN" }.usesWhiteCenterline)
        assertTrue(RashCatalog.tracks.first { it.country == "AUSTRALIA" }.usesWhiteCenterline)
        assertTrue(RashCatalog.tracks.first { it.regionLabel == "HONG KONG" }.usesWhiteCenterline)
        assertFalse(RashCatalog.tracks.first { it.country == "USA" }.usesWhiteCenterline)
        assertFalse(RashCatalog.tracks.first { it.country == "INDIA" }.usesWhiteCenterline)
    }

    @Test
    fun verifyTrafficAndPlayerStartRespectLhtAndRhtInLiveSimulation() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        // Check representative LHT + RHT tracks including Hong Kong vs Zhangjiajie
        val samples = listOf(
            RashCatalog.tracks.first { it.name == "METRO MANHATTAN EXPWY" }, // RHT
            RashCatalog.tracks.first { it.name == "MUMBAI SEA LINK" },       // LHT
            RashCatalog.tracks.first { it.name == "TOKYO SHUTO EXPRESS" },   // LHT
            RashCatalog.tracks.first { it.name == "SCOTTISH HIGHLANDS" },    // LHT
            RashCatalog.tracks.first { it.name == "GREAT OCEAN ROAD" },      // LHT
            RashCatalog.tracks.first { it.regionLabel == "HONG KONG" },      // LHT
            RashCatalog.tracks.first { it.name == "ZHANGJIAJIE CLIFFS" },    // RHT
            RashCatalog.tracks.first { it.name == "AUTOBAHN UNBOUND" }       // RHT
        )

        val prefs = app.getSharedPreferences("apex_rash_v1", android.content.Context.MODE_PRIVATE)
        for (track in samples) {
            // Fresh profile records only unlock the first circuit in each region. Mark this
            // sample as previously completed so startRace exercises the requested circuit,
            // rather than correctly rejecting it and leaving the initial Manhattan state.
            prefs.edit().clear().putInt("tr_place_${track.index}", 1).commit()
            val vm = RashViewModel(app)
            try {
                vm.pauseLoopForTest()
                vm.equipForTest(bikeId = 5, weapon = com.satishkumardhule.apexrash.rash.RashWeapon.FISTS, armorLvl = 4)
                vm.startRace(track.index)
                val start = vm.state.value
                assertEquals("Failed to start ${track.name}", track.name, start.trackName)
                assertEquals("Failed to select index ${track.index} for ${track.name}", track.index, start.selectedTrackIndex)
                if (track.isLeftHandTraffic) {
                    assertTrue("${track.name} (LHT) player must start in left lane (x < 0), got ${start.playerX}", start.playerX < 0f)
                    assertTrue("${track.name} (LHT) banner must mention LHT", start.eventBannerSub?.contains("LHT") == true)
                    assertTrue("${track.name} (LHT) rivals must grid on left side", start.rivals.filter { !it.isCop }.all { it.x < 0f })
                } else {
                    assertTrue("${track.name} (RHT) player must start in right lane (x > 0), got ${start.playerX}", start.playerX > 0f)
                    assertTrue("${track.name} (RHT) banner must mention RHT", start.eventBannerSub?.contains("RHT") == true)
                    assertTrue("${track.name} (RHT) rivals must grid on right side", start.rivals.filter { !it.isCop }.all { it.x > 0f })
                }

                // Advance race simulation long enough for both oncoming and same-way traffic to spawn and verify every car's lane side
                var sawOncoming = false
                var sawSameWay = false
                vm.setNitro(true)
                for (step in 0 until 1800) {
                    vm.stepSimulationForTest(0.032f)
                    val s = vm.state.value
                    for (car in s.traffic) {
                        if (track.isLeftHandTraffic) {
                            if (car.oncoming) {
                                sawOncoming = true
                                assertTrue("${track.name} (LHT) oncoming traffic must be on RIGHT (+x), got ${car.x}", car.x > 0f)
                            } else {
                                sawSameWay = true
                                assertTrue("${track.name} (LHT) same-way traffic must be on LEFT (-x), got ${car.x}", car.x < 0f)
                            }
                        } else {
                            if (car.oncoming) {
                                sawOncoming = true
                                assertTrue("${track.name} (RHT) oncoming traffic must be on LEFT (-x), got ${car.x}", car.x < 0f)
                            } else {
                                sawSameWay = true
                                assertTrue("${track.name} (RHT) same-way traffic must be on RIGHT (+x), got ${car.x}", car.x > 0f)
                            }
                        }
                    }
                    if (s.overlay != RashOverlay.None || (sawOncoming && sawSameWay && step >= 280)) break
                }
                assertTrue("Expected oncoming traffic to spawn on ${track.name}", sawOncoming)
                assertTrue("Expected same-way traffic to spawn on ${track.name}", sawSameWay)
            } finally {
                ShadowLooper.idleMainLooper()
            }
        }
    }
}
