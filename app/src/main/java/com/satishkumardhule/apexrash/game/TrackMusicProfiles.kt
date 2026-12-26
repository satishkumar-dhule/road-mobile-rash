package com.satishkumardhule.apexrash.game

import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather
import kotlin.math.pow

enum class MusicGenre {
    SYNTHWAVE_NIGHT,
    OUTRUN_COAST,
    DESERT_ROCK,
    ALPINE_TRANCE,
    MONSOON_PERCUSSION,
    INDUSTRIAL_FINALS,
    GARAGE_GROOVE
}

enum class MusicIntensity {
    MENU,
    RACE,
    PURSUIT,
    FINAL_STRETCH
}

data class TrackMusicProfile(
    val trackIndex: Int,
    val title: String,
    val genre: MusicGenre,
    val bpm: Int,
    val rootMidi: Int,
    val scaleSemitones: IntArray,
    val bassPattern: IntArray,
    val leadPattern: IntArray,
    val kickPattern: IntArray,
    val snarePattern: IntArray,
    val hatPattern: IntArray,
    val brightness: Float,
    val swing: Float,
    val reverbMix: Float,
    val hasBossEdge: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrackMusicProfile) return false
        return trackIndex == other.trackIndex &&
            title == other.title &&
            genre == other.genre &&
            bpm == other.bpm &&
            rootMidi == other.rootMidi &&
            scaleSemitones.contentEquals(other.scaleSemitones) &&
            bassPattern.contentEquals(other.bassPattern) &&
            leadPattern.contentEquals(other.leadPattern) &&
            kickPattern.contentEquals(other.kickPattern) &&
            snarePattern.contentEquals(other.snarePattern) &&
            hatPattern.contentEquals(other.hatPattern) &&
            brightness == other.brightness &&
            swing == other.swing &&
            reverbMix == other.reverbMix &&
            hasBossEdge == other.hasBossEdge
    }

    override fun hashCode(): Int {
        var result = trackIndex
        result = 31 * result + title.hashCode()
        result = 31 * result + genre.hashCode()
        result = 31 * result + bpm
        result = 31 * result + rootMidi
        result = 31 * result + scaleSemitones.contentHashCode()
        result = 31 * result + bassPattern.contentHashCode()
        result = 31 * result + leadPattern.contentHashCode()
        result = 31 * result + kickPattern.contentHashCode()
        result = 31 * result + snarePattern.contentHashCode()
        result = 31 * result + hatPattern.contentHashCode()
        result = 31 * result + brightness.hashCode()
        result = 31 * result + swing.hashCode()
        result = 31 * result + reverbMix.hashCode()
        result = 31 * result + hasBossEdge.hashCode()
        return result
    }
}

/**
 * Pure-Kotlin, zero-Android-dependency soundtrack mapper for all 56 Apex Rash world circuits
 * plus the mellow Garage / Home groove.
 */
object TrackMusicProfiles {

    private const val STEPS = 16

    // Musical scales (semitone offsets from rootMidi)
    private val NATURAL_MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)
    private val DORIAN = intArrayOf(0, 2, 3, 5, 7, 9, 10)
    private val MINOR_PENTATONIC = intArrayOf(0, 3, 5, 7, 10)
    private val HARMONIC_MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 11)
    private val MIXOLYDIAN = intArrayOf(0, 2, 4, 5, 7, 9, 10)
    private val PHRYGIAN_DOMINANT = intArrayOf(0, 1, 4, 5, 7, 8, 10)
    private val BHAIRAVI_RAGA = intArrayOf(0, 1, 3, 5, 7, 8, 10)

    // Bass root pools (MIDI 36..49 = C2..C#3, tight punchy bass range)
    private val SYNTHWAVE_ROOTS = intArrayOf(40, 41, 43, 45, 47, 48, 38)
    private val COAST_ROOTS = intArrayOf(43, 45, 47, 48, 50, 52, 41)
    private val DESERT_ROOTS = intArrayOf(38, 40, 41, 43, 45, 36, 46)
    private val ALPINE_ROOTS = intArrayOf(42, 44, 45, 47, 49, 50, 40)
    private val MONSOON_ROOTS = intArrayOf(38, 40, 43, 45, 46, 48, 37)
    private val INDUSTRIAL_ROOTS = intArrayOf(36, 38, 40, 41, 43, 37)

    // 16-step Bass Motif Banks (scale degrees, -1 = rest)
    private val SYNTHWAVE_BASS = arrayOf(
        intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 5, 5, 5, 5, 3, 3, 4, 4),
        intArrayOf(0, -1, 0, 0, 2, -1, 0, 0, 5, -1, 5, 5, 4, -1, 3, 4),
        intArrayOf(0, 0, 7, 0, 0, 0, 5, 0, 3, 3, 7, 3, 4, 4, 6, 4),
        intArrayOf(0, 0, 0, 2, 0, 0, 3, 0, 5, 5, 5, 3, 4, 4, 2, 0)
    )
    private val COAST_BASS = arrayOf(
        intArrayOf(0, -1, 0, 2, 4, -1, 4, 2, 5, -1, 5, 4, 3, -1, 2, 1),
        intArrayOf(0, 0, -1, 0, 3, 3, -1, 3, 5, 5, -1, 4, 2, 2, 3, 4),
        intArrayOf(0, -1, 4, 0, 2, -1, 5, 2, 4, -1, 6, 4, 3, -1, 1, 2),
        intArrayOf(0, 0, 2, -1, 4, 4, 5, -1, 3, 3, 4, -1, 2, 0, 1, 4)
    )
    private val DESERT_BASS = arrayOf(
        intArrayOf(0, 0, -1, 0, 0, 1, 0, -1, 3, 3, -1, 3, 4, -1, 1, 0),
        intArrayOf(0, -1, 0, 3, 0, -1, 4, 3, 0, -1, 0, 1, 5, 4, 3, 1),
        intArrayOf(0, 0, 0, -1, 3, 3, 2, -1, 0, 0, 0, -1, 4, 3, 1, 0),
        intArrayOf(0, 1, 0, 0, -1, 3, 4, 3, 0, 1, 0, 0, -1, 5, 4, 1)
    )
    private val ALPINE_BASS = arrayOf(
        intArrayOf(-1, 0, 0, -1, -1, 0, 0, -1, -1, 5, 5, -1, -1, 4, 4, -1),
        intArrayOf(0, -1, 0, 7, 0, -1, 0, 5, 3, -1, 3, 7, 4, -1, 4, 6),
        intArrayOf(-1, 0, 7, 0, -1, 0, 5, 0, -1, 3, 7, 3, -1, 2, 6, 4),
        intArrayOf(0, 0, -1, 0, 5, 5, -1, 5, 3, 3, -1, 3, 4, 4, -1, 2)
    )
    private val MONSOON_BASS = arrayOf(
        intArrayOf(0, -1, -1, 0, 1, -1, 0, -1, 4, -1, 3, 1, 0, -1, 1, -1),
        intArrayOf(0, 0, -1, 1, -1, 0, 3, -1, 0, 0, -1, 4, 3, -1, 1, 0),
        intArrayOf(0, -1, 3, 0, -1, 1, 0, -1, 5, -1, 4, 3, 1, -1, 0, 1),
        intArrayOf(0, -1, 0, -1, 4, 3, 1, -1, 0, -1, 0, 1, 3, -1, 4, 1)
    )
    private val INDUSTRIAL_BASS = arrayOf(
        intArrayOf(0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 4, 3, 1, 0),
        intArrayOf(0, -1, 0, 0, 0, 1, 0, -1, 3, -1, 0, 0, 4, 4, 1, 1),
        intArrayOf(0, 0, 7, 0, 1, 0, 7, 0, 0, 0, 6, 0, 4, 3, 1, 0),
        intArrayOf(0, 0, 0, 1, 0, 0, 3, 1, 0, 0, 0, 4, 3, 1, 0, 1)
    )

    // 16-step Lead Motif Banks (scale degrees, -1 = rest)
    private val SYNTHWAVE_LEAD = arrayOf(
        intArrayOf(4, -1, 7, -1, 6, -1, 4, 2, 4, -1, 7, -1, 9, -1, 7, -1),
        intArrayOf(7, -1, 6, 4, -1, 2, 4, -1, 5, -1, 4, 2, -1, 0, 2, -1),
        intArrayOf(0, 4, 7, 4, 2, 5, 7, 5, 3, 7, 9, 7, 4, 6, 7, 6),
        intArrayOf(7, 7, -1, 4, 6, -1, 7, -1, 9, -1, 7, 6, 4, -1, 2, -1)
    )
    private val COAST_LEAD = arrayOf(
        intArrayOf(4, -1, 5, 7, -1, 5, 4, 2, 0, -1, 2, 4, -1, 5, 4, -1),
        intArrayOf(7, -1, 4, -1, 5, 4, 2, -1, 4, -1, 2, -1, 0, 2, 4, -1),
        intArrayOf(0, 2, 4, 7, -1, 6, 4, 2, 3, 4, 5, 7, -1, 5, 4, 2),
        intArrayOf(4, 4, -1, 7, -1, 5, 4, -1, 2, 4, -1, 5, 7, -1, 4, -1)
    )
    private val DESERT_LEAD = arrayOf(
        intArrayOf(0, -1, 1, 2, -1, 4, 2, 1, 0, -1, 4, 5, 4, 2, 1, -1),
        intArrayOf(4, 4, -1, 5, 4, 2, 1, -1, 2, -1, 4, 2, 1, 0, -1, 0),
        intArrayOf(7, -1, 5, 4, -1, 2, 4, 5, 4, -1, 2, 1, 0, -1, 1, 2),
        intArrayOf(0, -1, 4, 1, 2, -1, 5, 4, 2, 1, 0, -1, 4, 2, 1, 0)
    )
    private val ALPINE_LEAD = arrayOf(
        intArrayOf(0, 4, 7, 9, 7, 4, 7, 9, 5, 7, 9, 11, 9, 7, 5, 4),
        intArrayOf(7, -1, 9, 7, 4, -1, 7, 4, 5, -1, 7, 5, 2, -1, 4, 5),
        intArrayOf(4, 7, 4, 9, 4, 7, 11, 9, 3, 7, 3, 9, 2, 5, 7, 4),
        intArrayOf(9, -1, 7, -1, 4, 5, 7, -1, 7, -1, 5, -1, 2, 4, 5, 7)
    )
    private val MONSOON_LEAD = arrayOf(
        intArrayOf(4, -1, 3, 1, 0, 1, 3, -1, 4, 5, 4, 3, 1, -1, 0, -1),
        intArrayOf(0, 1, 3, -1, 4, 3, 1, 0, 3, 4, 5, -1, 7, 5, 4, 3),
        intArrayOf(7, -1, 5, 4, 3, -1, 1, 3, 4, -1, 3, 1, 0, 1, 3, 4),
        intArrayOf(1, -1, 4, 3, 1, -1, 0, 1, 3, -1, 5, 4, 3, 1, 0, -1)
    )
    private val INDUSTRIAL_LEAD = arrayOf(
        intArrayOf(0, 0, 7, 0, 1, 0, 6, 0, 0, 0, 7, 0, 8, 7, 4, 1),
        intArrayOf(7, -1, 8, 7, 4, -1, 1, 0, 7, -1, 6, 4, 3, 1, 0, -1),
        intArrayOf(0, 1, 0, 7, 0, 1, 0, 6, 4, 3, 1, 0, 7, 6, 4, 1),
        intArrayOf(4, 4, -1, 7, 4, 1, 0, -1, 6, 6, -1, 7, 8, 7, 4, 1)
    )

    // 16-step Drum Pattern Banks (0 or 1)
    private val KICK_FOUR = intArrayOf(1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0)
    private val KICK_DRIVE = intArrayOf(1, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 0, 1, 0, 1, 0)
    private val KICK_ROCK = intArrayOf(1, 0, 1, 0, 0, 0, 1, 0, 1, 0, 0, 0, 0, 1, 0, 0)
    private val KICK_ROCK_ALT = intArrayOf(1, 0, 0, 1, 0, 0, 1, 0, 1, 0, 1, 0, 0, 0, 1, 0)
    private val KICK_MONSOON = intArrayOf(1, 0, 0, 1, 0, 0, 1, 0, 1, 0, 1, 0, 0, 1, 0, 0)
    private val KICK_MONSOON_ALT = intArrayOf(1, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 1, 0, 1, 0)
    private val KICK_INDUSTRIAL = intArrayOf(1, 0, 0, 0, 1, 0, 1, 0, 1, 0, 0, 1, 1, 0, 1, 0)
    private val KICK_GARAGE = intArrayOf(1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0)

    private val SNARE_BACK = intArrayOf(0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0)
    private val SNARE_GHOST = intArrayOf(0, 0, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 1)
    private val SNARE_TABLA = intArrayOf(0, 0, 1, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1, 0, 1, 1)
    private val SNARE_TABLA_ALT = intArrayOf(0, 1, 0, 0, 1, 0, 1, 0, 0, 0, 1, 0, 1, 0, 1, 0)
    private val SNARE_IND = intArrayOf(0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 1, 0, 0, 1)
    private val SNARE_SOFT = intArrayOf(0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0)

    private val HAT_OFF = intArrayOf(0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0)
    private val HAT_EIGHTH = intArrayOf(1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0)
    private val HAT_SIXTEENTH = intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1)
    private val HAT_SYNC = intArrayOf(1, 0, 1, 1, 0, 1, 1, 0, 1, 0, 1, 1, 1, 0, 1, 0)
    private val HAT_SOFT = intArrayOf(0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 1, 0, 1, 0)

    private val GENRE_TITLES = mapOf(
        MusicGenre.SYNTHWAVE_NIGHT to arrayOf("Neon Pulse", "Midnight Overdrive", "Afterglow Run", "Chrome Horizon"),
        MusicGenre.OUTRUN_COAST to arrayOf("Sunset Glide", "Salt Air Turbo", "Horizon Cruise", "Oceanic Drift"),
        MusicGenre.DESERT_ROCK to arrayOf("Red Dust Riff", "Canyon Throttle", "Mirage Grit", "Heatwave Engine"),
        MusicGenre.ALPINE_TRANCE to arrayOf("Glacier Lift", "Thin Air Surge", "Summit Echo", "Frostline Arps"),
        MusicGenre.MONSOON_PERCUSSION to arrayOf("Thunder Tala", "Monsoon Rush", "Storm Drum", "Rainline Groove"),
        MusicGenre.INDUSTRIAL_FINALS to arrayOf("Iron Redline", "Apex Overclock", "Final Circuit", "Steel Ignition")
    )

    fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun garageProfile(): TrackMusicProfile = TrackMusicProfile(
        trackIndex = -1,
        title = "Apex Garage Groove",
        genre = MusicGenre.GARAGE_GROOVE,
        bpm = 104,
        rootMidi = 45, // A2 warm lounge key
        scaleSemitones = DORIAN,
        bassPattern = intArrayOf(0, -1, -1, 0, -1, -1, 3, -1, 4, -1, -1, 2, -1, -1, 1, -1),
        leadPattern = intArrayOf(4, -1, -1, 7, -1, -1, 5, -1, 4, -1, 2, -1, 0, -1, -1, -1),
        kickPattern = KICK_GARAGE.copyOf(),
        snarePattern = SNARE_SOFT.copyOf(),
        hatPattern = HAT_SOFT.copyOf(),
        brightness = 0.36f,
        swing = 0.14f,
        reverbMix = 0.42f,
        hasBossEdge = false
    )

    fun forTrackIndex(
        index: Int,
        tracks: List<RashTrack> = RashCatalog.tracks
    ): TrackMusicProfile {
        val track = tracks.firstOrNull { it.index == index } ?: return garageProfile()
        return forTrack(track)
    }

    fun forTrack(track: RashTrack): TrackMusicProfile {
        val genre = classifyGenre(track)
        val seed = stableHash(track.index, track.name, track.worldRegion)
        val isBoss = RashCatalog.isBossTrack(track.index) || track.difficultyTier >= 5
        val variant = track.index.coerceAtLeast(0)

        val scale = pickScale(genre, seed)
        val rootMidi = pickRoot(genre, seed, variant)
        val bpm = pickBpm(genre, track, seed)

        val bassPattern = rotatePattern(pickBass(genre, variant), (seed ushr 3) % 4 * 2)
        val leadPattern = varyLead(pickLead(genre, variant), (seed ushr 5) % 3, variant)

        val kickPattern = pickKick(genre, variant)
        val snarePattern = pickSnare(genre, variant)
        val hatPattern = pickHat(genre, track, variant)

        val (brightness, swing, reverbMix) = pickFeel(genre, track)
        val title = buildTitle(track, genre, variant)

        return TrackMusicProfile(
            trackIndex = track.index,
            title = title,
            genre = genre,
            bpm = bpm,
            rootMidi = rootMidi,
            scaleSemitones = scale,
            bassPattern = bassPattern,
            leadPattern = leadPattern,
            kickPattern = kickPattern,
            snarePattern = snarePattern,
            hatPattern = hatPattern,
            brightness = brightness,
            swing = swing,
            reverbMix = reverbMix,
            hasBossEdge = isBoss
        )
    }

    private fun classifyGenre(track: RashTrack): MusicGenre {
        val upper = track.name.uppercase()
        return when {
            // Iconic finals & no-limit endgame sprints
            "FINALS" in upper || "AUTOBAHN" in upper -> MusicGenre.INDUSTRIAL_FINALS

            // India monsoon / urban pulse
            track.country == "INDIA" &&
                (track.biome.weather == RashWeather.RAIN || track.isUrban) ->
                MusicGenre.MONSOON_PERCUSSION

            // Night urban highways (Tokyo, Miami, Paris, Seoul, HK, Dubai, Neo-Manhattan, Trans-Java) & midnight touge
            (track.biome.isNight && track.isUrban) || "TOUGE" in upper ->
                MusicGenre.SYNTHWAVE_NIGHT

            // Snow, glacier, high alpine passes & misty peaks
            track.biome.weather == RashWeather.SNOW ||
                "STELVIO" in upper ||
                "TRANSFAGARASAN" in upper ||
                "HIGHLANDS" in upper ||
                "TAIPEI MT" in upper ||
                "ZHANGJIAJIE" in upper ->
                MusicGenre.ALPINE_TRANCE

            // Arid deserts, canyons, dunes, salt flats & volcanic ash
            track.isDesert -> MusicGenre.DESERT_ROCK

            // Tropical monsoon rain & jungle passes
            (track.biome.weather == RashWeather.RAIN &&
                (track.worldRegion == "INDIA" ||
                    track.worldRegion == "S.AMER" ||
                    "EVERGLADES" in upper ||
                    "HA GIANG" in upper)) ||
                "MAE HONG SON" in upper ->
                MusicGenre.MONSOON_PERCUSSION

            // Coastal & sunlit ocean runs
            track.biome.hasOceanLeft -> MusicGenre.OUTRUN_COAST

            // Clean sunlit starter city run
            track.index == 0 -> MusicGenre.OUTRUN_COAST

            // Remaining daytime non-desert routes
            else -> MusicGenre.INDUSTRIAL_FINALS
        }
    }

    private fun pickScale(genre: MusicGenre, seed: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> if (seed % 2 == 0) NATURAL_MINOR else HARMONIC_MINOR
        MusicGenre.OUTRUN_COAST -> if (seed % 2 == 0) MIXOLYDIAN else DORIAN
        MusicGenre.DESERT_ROCK -> if (seed % 3 == 0) MINOR_PENTATONIC else PHRYGIAN_DOMINANT
        MusicGenre.ALPINE_TRANCE -> if (seed % 2 == 0) NATURAL_MINOR else DORIAN
        MusicGenre.MONSOON_PERCUSSION -> if (seed % 2 == 0) BHAIRAVI_RAGA else PHRYGIAN_DOMINANT
        MusicGenre.INDUSTRIAL_FINALS -> if (seed % 2 == 0) HARMONIC_MINOR else PHRYGIAN_DOMINANT
        MusicGenre.GARAGE_GROOVE -> DORIAN
    }.copyOf()

    private fun pickRoot(genre: MusicGenre, seed: Int, variant: Int): Int {
        val pool = when (genre) {
            MusicGenre.SYNTHWAVE_NIGHT -> SYNTHWAVE_ROOTS
            MusicGenre.OUTRUN_COAST -> COAST_ROOTS
            MusicGenre.DESERT_ROCK -> DESERT_ROOTS
            MusicGenre.ALPINE_TRANCE -> ALPINE_ROOTS
            MusicGenre.MONSOON_PERCUSSION -> MONSOON_ROOTS
            MusicGenre.INDUSTRIAL_FINALS -> INDUSTRIAL_ROOTS
            MusicGenre.GARAGE_GROOVE -> intArrayOf(45)
        }
        return pool[((variant + seed) and 0x7FFFFFFF) % pool.size]
    }

    private fun pickBpm(genre: MusicGenre, track: RashTrack, seed: Int): Int {
        val base = when (genre) {
            MusicGenre.SYNTHWAVE_NIGHT -> 118 + (track.difficultyTier * 2) + (seed % 5)
            MusicGenre.OUTRUN_COAST -> 124 + (track.difficultyTier * 2) + (seed % 6)
            MusicGenre.DESERT_ROCK -> 126 + (track.difficultyTier * 3) + (seed % 6)
            MusicGenre.ALPINE_TRANCE -> 134 + (track.difficultyTier * 2) + (seed % 7)
            MusicGenre.MONSOON_PERCUSSION -> 128 + (track.difficultyTier * 3) + (seed % 6)
            MusicGenre.INDUSTRIAL_FINALS -> 144 + (track.difficultyTier * 2) + (seed % 6)
            MusicGenre.GARAGE_GROOVE -> 104
        }
        val rageBump = ((track.roadRageLevel - 0.8f).coerceAtLeast(0f) * 6f).toInt()
        return (base + rageBump).coerceIn(116, 160)
    }

    private fun pickBass(genre: MusicGenre, variant: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> SYNTHWAVE_BASS[variant % SYNTHWAVE_BASS.size]
        MusicGenre.OUTRUN_COAST -> COAST_BASS[variant % COAST_BASS.size]
        MusicGenre.DESERT_ROCK -> DESERT_BASS[variant % DESERT_BASS.size]
        MusicGenre.ALPINE_TRANCE -> ALPINE_BASS[variant % ALPINE_BASS.size]
        MusicGenre.MONSOON_PERCUSSION -> MONSOON_BASS[variant % MONSOON_BASS.size]
        MusicGenre.INDUSTRIAL_FINALS -> INDUSTRIAL_BASS[variant % INDUSTRIAL_BASS.size]
        MusicGenre.GARAGE_GROOVE -> SYNTHWAVE_BASS[0]
    }

    private fun pickLead(genre: MusicGenre, variant: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> SYNTHWAVE_LEAD[variant % SYNTHWAVE_LEAD.size]
        MusicGenre.OUTRUN_COAST -> COAST_LEAD[variant % COAST_LEAD.size]
        MusicGenre.DESERT_ROCK -> DESERT_LEAD[variant % DESERT_LEAD.size]
        MusicGenre.ALPINE_TRANCE -> ALPINE_LEAD[variant % ALPINE_LEAD.size]
        MusicGenre.MONSOON_PERCUSSION -> MONSOON_LEAD[variant % MONSOON_LEAD.size]
        MusicGenre.INDUSTRIAL_FINALS -> INDUSTRIAL_LEAD[variant % INDUSTRIAL_LEAD.size]
        MusicGenre.GARAGE_GROOVE -> COAST_LEAD[0]
    }

    private fun pickKick(genre: MusicGenre, variant: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> if (variant % 2 == 0) KICK_FOUR else KICK_DRIVE
        MusicGenre.OUTRUN_COAST -> if (variant % 2 == 0) KICK_FOUR else KICK_DRIVE
        MusicGenre.DESERT_ROCK -> if (variant % 2 == 0) KICK_ROCK else KICK_ROCK_ALT
        MusicGenre.ALPINE_TRANCE -> KICK_FOUR
        MusicGenre.MONSOON_PERCUSSION -> if (variant % 2 == 0) KICK_MONSOON else KICK_MONSOON_ALT
        MusicGenre.INDUSTRIAL_FINALS -> KICK_INDUSTRIAL
        MusicGenre.GARAGE_GROOVE -> KICK_GARAGE
    }.copyOf()

    private fun pickSnare(genre: MusicGenre, variant: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> if (variant % 2 == 0) SNARE_BACK else SNARE_GHOST
        MusicGenre.OUTRUN_COAST -> SNARE_BACK
        MusicGenre.DESERT_ROCK -> if (variant % 2 == 0) SNARE_BACK else SNARE_GHOST
        MusicGenre.ALPINE_TRANCE -> if (variant % 3 == 0) SNARE_BACK else SNARE_GHOST
        MusicGenre.MONSOON_PERCUSSION -> if (variant % 2 == 0) SNARE_TABLA else SNARE_TABLA_ALT
        MusicGenre.INDUSTRIAL_FINALS -> SNARE_IND
        MusicGenre.GARAGE_GROOVE -> SNARE_SOFT
    }.copyOf()

    private fun pickHat(genre: MusicGenre, track: RashTrack, variant: Int): IntArray = when (genre) {
        MusicGenre.SYNTHWAVE_NIGHT -> if (variant % 2 == 0) HAT_EIGHTH else HAT_OFF
        MusicGenre.OUTRUN_COAST -> if (variant % 2 == 0) HAT_EIGHTH else HAT_SYNC
        MusicGenre.DESERT_ROCK -> HAT_EIGHTH
        MusicGenre.ALPINE_TRANCE -> if (track.difficultyTier >= 4) HAT_SIXTEENTH else HAT_OFF
        MusicGenre.MONSOON_PERCUSSION -> if (variant % 2 == 0) HAT_SYNC else HAT_SIXTEENTH
        MusicGenre.INDUSTRIAL_FINALS -> HAT_SIXTEENTH
        MusicGenre.GARAGE_GROOVE -> HAT_SOFT
    }.copyOf()

    private fun pickFeel(genre: MusicGenre, track: RashTrack): Triple<Float, Float, Float> {
        val tierLift = ((track.difficultyTier - 1) * 0.04f).coerceIn(0f, 0.16f)
        return when (genre) {
            MusicGenre.SYNTHWAVE_NIGHT -> Triple(0.58f + tierLift, 0.04f, 0.34f)
            MusicGenre.OUTRUN_COAST -> Triple(0.68f + tierLift * 0.6f, 0.06f, 0.28f)
            MusicGenre.DESERT_ROCK -> Triple(0.62f + tierLift, 0.08f, 0.18f)
            MusicGenre.ALPINE_TRANCE -> Triple(0.76f + tierLift * 0.5f, 0.0f, 0.44f)
            MusicGenre.MONSOON_PERCUSSION -> Triple(0.54f + tierLift, 0.10f, 0.32f)
            MusicGenre.INDUSTRIAL_FINALS -> Triple(0.80f + tierLift * 0.5f, 0.02f, 0.20f)
            MusicGenre.GARAGE_GROOVE -> Triple(0.36f, 0.14f, 0.42f)
        }
    }

    private fun buildTitle(track: RashTrack, genre: MusicGenre, variant: Int): String {
        val prettyPlace = track.name
            .lowercase()
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch -> ch.uppercase() }
            }
        val pool = GENRE_TITLES[genre] ?: arrayOf("Road Theme")
        val suffix = pool[((variant + stableHash(track.index, track.name, track.regionLabel)) and 0x7FFFFFFF) % pool.size]
        return "$prettyPlace — $suffix"
    }

    private fun rotatePattern(src: IntArray, shift: Int): IntArray {
        val out = IntArray(STEPS)
        val s = ((shift % STEPS) + STEPS) % STEPS
        for (i in 0 until STEPS) {
            out[i] = src[(i + s) % STEPS]
        }
        return out
    }

    private fun varyLead(src: IntArray, shiftSteps: Int, variant: Int): IntArray {
        val rotated = rotatePattern(src, shiftSteps * 2)
        // Subtle deterministic motif shift on alternate tracks so consecutive loops stay fresh
        val degreeOffset = if (variant % 3 == 2) 1 else 0
        if (degreeOffset == 0) return rotated
        for (i in 0 until STEPS) {
            val v = rotated[i]
            if (v >= 0) rotated[i] = (v + degreeOffset).coerceAtMost(11)
        }
        return rotated
    }

    private fun stableHash(index: Int, a: String, b: String): Int {
        var h = index * 31 + 17
        for (ch in a) h = h * 31 + ch.code
        for (ch in b) h = h * 31 + ch.code
        return h and 0x7FFFFFFF
    }
}
