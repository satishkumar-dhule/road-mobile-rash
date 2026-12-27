package com.satishkumardhule.apexrash

import com.satishkumardhule.apexrash.rash.FloraStyle
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RashRegionPacks
import com.satishkumardhule.apexrash.rash.RegionPackId
import com.satishkumardhule.apexrash.rash.toPropKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RashRegionalPackInvariantTest {

    @Test
    fun indiaAssetsOnlyAllowedForIndiaTracks() {
        RashCatalog.tracks.forEach { track ->
            val pack = RashRegionPacks.forTrack(track)
            if (track.worldRegion.equals("INDIA", ignoreCase = true)) {
                assertTrue("India track should allow Indian assets: ${track.name}", pack.allowIndianAssets)
            } else {
                assertFalse("Non-India track must not allow Indian assets: ${track.name}", pack.allowIndianAssets)
            }
        }
    }

    @Test
    fun autobahnDoesNotAllowRedTrafficSignals() {
        val autobahn = RashCatalog.tracks.first { it.name.contains("AUTOBAHN", ignoreCase = true) }
        val pack = RashRegionPacks.forTrack(autobahn)
        assertFalse(pack.allowRedTrafficSignals)
    }

    @Test
    fun everyRegionPackIsRepresentedInTheTrackCatalog() {
        val coveredPacks = RashCatalog.tracks.map { RashRegionPacks.forTrack(it).id }.toSet()
        assertEquals(RegionPackId.values().toSet(), coveredPacks)
    }

    @Test
    fun floraStylesKeepDistinctRegionalPropIdentities() {
        val expected = mapOf(
            FloraStyle.PALM to RashPropKind.PALM,
            FloraStyle.PINE to RashPropKind.PINE,
            FloraStyle.CACTUS to RashPropKind.CACTUS,
            FloraStyle.ACACIA to RashPropKind.ACACIA,
            FloraStyle.EUCALYPTUS to RashPropKind.EUCALYPTUS,
            FloraStyle.BAMBOO to RashPropKind.BAMBOO,
            FloraStyle.OLIVE_CYPRESS to RashPropKind.OLIVE_CYPRESS,
            FloraStyle.SALTBUSH to RashPropKind.SALTBUSH,
            FloraStyle.KARST to RashPropKind.KARST,
            FloraStyle.BASALT to RashPropKind.BASALT,
            FloraStyle.NONE to RashPropKind.NONE
        )
        expected.forEach { (flora, prop) -> assertEquals(flora.name, prop, flora.toPropKind()) }
        assertEquals(
            "Non-empty flora styles must not collapse into shared generic props",
            expected.filterKeys { it != FloraStyle.NONE }.values.toSet().size,
            expected.size - 1
        )
    }

    @Test
    fun tunnelAndBridgePlacementDoesNotDependOnTrackIndex() {
        RashCatalog.tracks.forEach { track ->
            val reindexed = track.copy(index = track.index + 1000)
            assertEquals("Urban classification for ${track.name}", track.isUrban, reindexed.isUrban)
            val expectedStructure = RashCatalog.buildSegments(track).map { it.inTunnel to it.onBridge }
            val reindexedStructure = RashCatalog.buildSegments(reindexed).map { it.inTunnel to it.onBridge }
            assertEquals("Structure placement for ${track.name}", expectedStructure, reindexedStructure)
        }
    }

    @Test
    fun generatedNonUrbanFloraMatchesItsPackIdentity() {
        RashCatalog.tracks.filterNot { it.isUrban }.forEach { track ->
            val pack = RashRegionPacks.forTrack(track)
            val segments = RashCatalog.buildSegments(track)
            val generatesFoliage = !track.biome.isNight || track.isTropical || track.isDesert
            if (generatesFoliage && pack.floraLeft != FloraStyle.NONE && !track.biome.hasOceanLeft) {
                val actualLeft = segments.map { it.leftProp }.distinct().joinToString(",")
                assertTrue("Left flora identity missing for ${track.name}: ${pack.floraLeft}; actual=${actualLeft}", segments.any { it.leftProp == pack.floraLeft.toPropKind() })
            }
            if (generatesFoliage && pack.floraRight != FloraStyle.NONE) {
                assertTrue("Right flora identity missing for ${track.name}: ${pack.floraRight}", segments.any { it.rightProp == pack.floraRight.toPropKind() })
            }
        }
    }

    @Test
    fun wildlifeAndFrostAreRegionAndWeatherGated() {
        RashCatalog.tracks.forEach { track ->
            val pack = RashRegionPacks.forTrack(track)
            if (track.worldRegion.equals("INDIA", ignoreCase = true)) {
                assertTrue("India track should include cattle: ${track.name}", pack.wildlifeKinds.contains(com.satishkumardhule.apexrash.rash.RoadHazardKind.CATTLE))
            } else {
                assertFalse("Non-India track must not include cattle: ${track.name}", pack.wildlifeKinds.contains(com.satishkumardhule.apexrash.rash.RoadHazardKind.CATTLE))
                assertFalse("Non-India track must not include dog packs by default: ${track.name}", pack.wildlifeKinds.contains(com.satishkumardhule.apexrash.rash.RoadHazardKind.DOG_PACK))
            }
            if (track.biome.weather != com.satishkumardhule.apexrash.rash.RashWeather.SNOW) {
                assertFalse("Frost only allowed on snow tracks: ${track.name}", pack.allowFrostDendrites)
            }
        }
    }
}
