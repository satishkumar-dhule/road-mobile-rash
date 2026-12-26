package com.satishkumardhule.apexrash

import com.satishkumardhule.apexrash.game.MusicGenre
import com.satishkumardhule.apexrash.game.TrackMusicProfiles
import com.satishkumardhule.apexrash.rash.RashCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TrackMusicProfilesTest {

    @Test
    fun all56TracksResolveToValidProfiles() {
        val tracks = RashCatalog.tracks
        assertEquals("Expected 56 total world circuits", 56, tracks.size)

        for (track in tracks) {
            val profile = TrackMusicProfiles.forTrack(track)
            assertEquals("trackIndex mismatch for ${track.name}", track.index, profile.trackIndex)
            assertTrue("title blank for ${track.name}", profile.title.isNotBlank())
            assertTrue("BPM out of range for ${track.name}: ${profile.bpm}", profile.bpm in 95..175)
            assertTrue("rootMidi out of range for ${track.name}: ${profile.rootMidi}", profile.rootMidi in 36..64)
            assertTrue("scale empty for ${track.name}", profile.scaleSemitones.isNotEmpty())
            assertEquals("bassPattern length for ${track.name}", 16, profile.bassPattern.size)
            assertEquals("leadPattern length for ${track.name}", 16, profile.leadPattern.size)
            assertEquals("kickPattern length for ${track.name}", 16, profile.kickPattern.size)
            assertEquals("snarePattern length for ${track.name}", 16, profile.snarePattern.size)
            assertEquals("hatPattern length for ${track.name}", 16, profile.hatPattern.size)
            assertTrue("kick values must be 0..1 for ${track.name}", profile.kickPattern.all { it in 0..1 })
            assertTrue("snare values must be 0..1 for ${track.name}", profile.snarePattern.all { it in 0..1 })
            assertTrue("hat values must be 0..1 for ${track.name}", profile.hatPattern.all { it in 0..1 })
            assertTrue("bass offsets invalid for ${track.name}", profile.bassPattern.all { it == -1 || it in 0..14 })
            assertTrue("lead offsets invalid for ${track.name}", profile.leadPattern.all { it == -1 || it in 0..14 })
            assertTrue("brightness out of bounds for ${track.name}", profile.brightness in 0f..1f)
            assertTrue("swing out of bounds for ${track.name}", profile.swing in 0f..0.3f)
            assertTrue("reverbMix out of bounds for ${track.name}", profile.reverbMix in 0f..1f)
            assertTrue("at least one bass hit required for ${track.name}", profile.bassPattern.any { it >= 0 })
            assertTrue("at least one lead hit required for ${track.name}", profile.leadPattern.any { it >= 0 })
            assertTrue("at least one kick hit required for ${track.name}", profile.kickPattern.any { it > 0 })
        }
    }

    @Test
    fun midiToHzTuningIsAccurateAndFinite() {
        assertEquals(440.0, TrackMusicProfiles.midiToHz(69), 1e-6)
        assertEquals(220.0, TrackMusicProfiles.midiToHz(57), 1e-6)
        assertEquals(880.0, TrackMusicProfiles.midiToHz(81), 1e-6)

        var prev = 0.0
        for (midi in 0..127) {
            val hz = TrackMusicProfiles.midiToHz(midi)
            assertFalse("NaN at MIDI $midi", hz.isNaN())
            assertFalse("Inf at MIDI $midi", hz.isInfinite())
            assertTrue("Non-monotonic at MIDI $midi: $hz <= $prev", hz > prev)
            prev = hz
        }
    }

    @Test
    fun biomeAndRegionGenreAuthenticityMatchesWorldTracks() {
        val byName = RashCatalog.tracks.associateBy { it.name }

        // Night urban -> SYNTHWAVE_NIGHT
        for (name in listOf(
            "NEO-MANHATTAN BY NIGHT",
            "MIAMI CAUSEWAY",
            "PARIS PERIPHERIQUE",
            "TOKYO SHUTO EXPRESS",
            "SEOUL HAN RIVER",
            "HONG KONG PEAK",
            "DUBAI HYPERWAY"
        )) {
            val t = byName.getValue(name)
            assertEquals("Expected SYNTHWAVE_NIGHT for $name", MusicGenre.SYNTHWAVE_NIGHT, TrackMusicProfiles.forTrack(t).genre)
        }

        // Desert -> DESERT_ROCK
        for (name in listOf(
            "REDLINE CANYON",
            "ROUTE 66 MOJAVE",
            "THAR DESERT RALLY",
            "GOBI DUNE RUN",
            "WADI RUM CANYON",
            "OUTBACK REDLINE"
        )) {
            val t = byName.getValue(name)
            assertEquals("Expected DESERT_ROCK for $name", MusicGenre.DESERT_ROCK, TrackMusicProfiles.forTrack(t).genre)
        }

        // Snow / Alpine -> ALPINE_TRANCE
        for (name in listOf(
            "LEH-MANALI PASS",
            "SPITI VALLEY DIRT",
            "STELVIO PASS",
            "TROLLSTIGEN ICE",
            "HOKKAIDO BLIZZARD"
        )) {
            val t = byName.getValue(name)
            assertEquals("Expected ALPINE_TRANCE for $name", MusicGenre.ALPINE_TRANCE, TrackMusicProfiles.forTrack(t).genre)
        }

        // Coast / Ocean -> OUTRUN_COAST
        for (name in listOf(
            "PACIFIC COAST 1",
            "AMALFI CLIFFSIDE",
            "RIO COASTAL LOOP",
            "GREAT OCEAN ROAD",
            "GOA COASTAL DRIFT"
        )) {
            val t = byName.getValue(name)
            assertEquals("Expected OUTRUN_COAST for $name", MusicGenre.OUTRUN_COAST, TrackMusicProfiles.forTrack(t).genre)
        }

        // India monsoon/urban & monsoon rain -> MONSOON_PERCUSSION
        for (name in listOf(
            "MUMBAI SEA LINK",
            "KOLKATA TRAM RUSH",
            "KODAIKANAL HAIRPINS",
            "BENGALURU GRIDLOCK",
            "TRANS-AMAZON MUD",
            "YUNGAS DEATH ROAD",
            "EVERGLADES ALLEY"
        )) {
            val t = byName.getValue(name)
            assertEquals("Expected MONSOON_PERCUSSION for $name", MusicGenre.MONSOON_PERCUSSION, TrackMusicProfiles.forTrack(t).genre)
        }

        // Finals -> INDUSTRIAL_FINALS
        for (name in listOf("GHATS FINALS", "AUTOBAHN UNBOUND")) {
            val t = byName.getValue(name)
            assertEquals("Expected INDUSTRIAL_FINALS for $name", MusicGenre.INDUSTRIAL_FINALS, TrackMusicProfiles.forTrack(t).genre)
        }
    }

    @Test
    fun catalogHasRichVarietyAndDistinctTrackMotifs() {
        val profiles = RashCatalog.tracks.map { TrackMusicProfiles.forTrack(it) }

        val genres = profiles.map { it.genre }.toSet()
        assertTrue("Expected all 6 race genres used, got $genres", genres.size == 6)
        assertFalse("GARAGE_GROOVE should be reserved for menus", MusicGenre.GARAGE_GROOVE in genres)

        val roots = profiles.map { it.rootMidi }.toSet()
        assertTrue("Expected at least 8 distinct root keys, got ${roots.size}", roots.size >= 8)

        val bpms = profiles.map { it.bpm }.toSet()
        assertTrue("Expected at least 15 distinct BPMs, got ${bpms.size}", bpms.size >= 15)

        val titles = profiles.map { it.title }.toSet()
        assertEquals("Expected unique soundtrack titles for all 56 tracks", 56, titles.size)

        // Consecutive tracks should never feel identical
        for (i in 0 until profiles.lastIndex) {
            val a = profiles[i]
            val b = profiles[i + 1]
            val identicalMotif = a.genre == b.genre &&
                a.rootMidi == b.rootMidi &&
                a.bassPattern.contentEquals(b.bassPattern) &&
                a.leadPattern.contentEquals(b.leadPattern)
            assertFalse("Consecutive tracks ${a.trackIndex} and ${b.trackIndex} share identical motif", identicalMotif)
        }
    }

    @Test
    fun garageProfileAndLookupHelpersWorkSafely() {
        val garage = TrackMusicProfiles.garageProfile()
        assertEquals(MusicGenre.GARAGE_GROOVE, garage.genre)
        assertTrue("Garage BPM should be mellow: ${garage.bpm}", garage.bpm in 95..112)
        assertEquals(16, garage.bassPattern.size)
        assertEquals(16, garage.leadPattern.size)
        assertEquals(16, garage.kickPattern.size)
        assertFalse(garage.hasBossEdge)

        // Safe fallback on out-of-range index
        assertEquals(garage, TrackMusicProfiles.forTrackIndex(-1))
        assertEquals(garage, TrackMusicProfiles.forTrackIndex(999))

        // Determinism check
        val track0 = RashCatalog.tracks.first()
        val p1 = TrackMusicProfiles.forTrack(track0)
        val p2 = TrackMusicProfiles.forTrackIndex(0)
        assertEquals(p1, p2)

        // Boss tracks get boss edge
        for (idx in RashCatalog.bossTrackIndices) {
            val bossProfile = TrackMusicProfiles.forTrackIndex(idx)
            assertTrue("Expected hasBossEdge=true for boss track $idx", bossProfile.hasBossEdge)
        }
    }

    @Test
    fun verifyNoExcessiveTempoJumpsWithinGarageComparison() {
        val garage = TrackMusicProfiles.garageProfile()
        val minRaceBpm = RashCatalog.tracks.minOf { TrackMusicProfiles.forTrack(it).bpm }
        assertTrue("Race music should lift energy above garage (minRace=$minRaceBpm, garage=${garage.bpm})", abs(minRaceBpm - garage.bpm) >= 12)
    }
}
