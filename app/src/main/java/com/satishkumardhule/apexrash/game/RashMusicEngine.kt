package com.satishkumardhule.apexrash.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.satishkumardhule.apexrash.rash.RashTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Low-latency, zero-allocation-per-sample procedural multi-stem music engine.
 * Synthesizes biome-authentic race loops + mellow Garage groove on a single daemon AudioTrack thread,
 * with smooth crossfades, adaptive race intensity, slow-mo damping, and Android AudioFocus support
 * so external music apps (Spotify, calls, nav) take priority cleanly.
 */
class RashMusicEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val sampleRate = 24000
    private val chunkFrames = 512

    private val lock = Object()

    @Volatile private var released = false
    @Volatile private var paused = false
    @Volatile private var hasAudioFocus = false
    @Volatile private var duckFactor = 1.0f

    @Volatile var musicEnabled: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            if (value && !paused) {
                requestFocus()
                ensureWorkerStarted()
            } else if (!value) {
                abandonFocus()
            }
            wakeEngine()
        }

    @Volatile var musicVolume: Float = 0.72f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile var intensity: MusicIntensity = MusicIntensity.MENU
    @Volatile var slowMo: Boolean = false
    @Volatile var nitroActive: Boolean = false
    @Volatile var impactDuck: Float = 1.0f

    @Volatile var nowPlayingTitle: String = ""
        private set

    @Volatile var currentGenre: MusicGenre = MusicGenre.GARAGE_GROOVE
        private set

    @Volatile var currentTrackIndex: Int = -1
        private set

    @Volatile private var pendingProfile: TrackMusicProfile? = null
    @Volatile private var started = false

    private var workerThread: Thread? = null
    @Volatile private var focusRequest: AudioFocusRequest? = null

    @Volatile var onAudioFocusStateChanged: ((pausedByFocus: Boolean, duckFactor: Float) -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckFactor = 1.0f
                hasAudioFocus = true
                onAudioFocusStateChanged?.invoke(false, 1.0f)
                ensureWorkerStarted()
                wakeEngine()
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                duckFactor = 1.0f
                onAudioFocusStateChanged?.invoke(true, 1.0f)
                wakeEngine()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                onAudioFocusStateChanged?.invoke(true, duckFactor)
                wakeEngine()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckFactor = 0.25f
                onAudioFocusStateChanged?.invoke(false, 0.25f)
            }
        }
    }

    init {
        val garage = TrackMusicProfiles.garageProfile()
        pendingProfile = garage
        nowPlayingTitle = garage.title
        currentGenre = garage.genre
        currentTrackIndex = garage.trackIndex
    }

    fun start() {
        if (released) return
        started = true
        if (musicEnabled && !paused) {
            requestFocus()
        }
        ensureWorkerStarted()
    }

    private fun ensureWorkerStarted() {
        if (!started || released || !musicEnabled || paused || !hasAudioFocus) return
        synchronized(lock) {
            if (!started || released || !musicEnabled || paused || !hasAudioFocus) return
            if (workerThread != null) {
                lock.notifyAll()
                return
            }
            val t = Thread(::runLoop, "RashMusicEngine").apply {
                isDaemon = true
            }
            workerThread = t
            t.start()
        }
    }

    fun setTrack(profile: TrackMusicProfile) {
        if (released) return
        if (profile.trackIndex == currentTrackIndex &&
            profile.genre == currentGenre &&
            profile.title == nowPlayingTitle
        ) {
            return
        }
        currentTrackIndex = profile.trackIndex
        currentGenre = profile.genre
        nowPlayingTitle = profile.title
        pendingProfile = profile
        wakeEngine()
    }

    fun setTrackFor(track: RashTrack) {
        setTrack(TrackMusicProfiles.forTrack(track))
    }

    fun setMenuGarage() {
        setTrack(TrackMusicProfiles.garageProfile())
        intensity = MusicIntensity.MENU
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (isPaused) {
            abandonFocus()
        } else if (musicEnabled) {
            requestFocus()
            ensureWorkerStarted()
        }
        wakeEngine()
    }

    fun onAudioBecomingNoisy() {
        setPaused(true)
    }

    fun release() {
        if (released) return
        released = true
        started = false
        pendingProfile = null
        abandonFocus()
        val threadToStop: Thread?
        synchronized(lock) {
            threadToStop = workerThread
            workerThread = null
            lock.notifyAll()
        }
        threadToStop?.interrupt()
    }

    private fun wakeEngine() {
        synchronized(lock) {
            lock.notifyAll()
        }
    }

    private fun requestFocus() {
        val am = audioManager ?: run {
            duckFactor = 1.0f
            hasAudioFocus = true
            onAudioFocusStateChanged?.invoke(false, 1.0f)
            return
        }
        val granted = try {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                    .also { focusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Throwable) {
            true
        }
        if (granted) {
            duckFactor = 1.0f
            hasAudioFocus = true
            onAudioFocusStateChanged?.invoke(false, 1.0f)
        } else {
            hasAudioFocus = false
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        } catch (_: Throwable) {
            // Safe ignore during shutdown
        }
        hasAudioFocus = false
    }

    private fun runLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
            // Non-critical on JVM / restricted devices
        }

        val chunkBytes = chunkFrames * 4
        val hwMin = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).let { if (it > 0) it else chunkBytes * 4 }
        val targetBytes = hwMin.coerceAtLeast(chunkBytes * 6)
        val minBufBytes = ((targetBytes + chunkBytes - 1) / chunkBytes) * chunkBytes

        val pcmBuffer = ShortArray(chunkFrames * 2)
        val deckA = VoiceDeck(sampleRate)
        val deckB = VoiceDeck(sampleRate)
        var activeIsA = true
        var crossfade = 1.0f // 1.0 = fully on active deck
        val crossfadeStep = 1.0f / (sampleRate * 0.70f) // smooth ~700ms crossfade

        // Master stereo slow-mo, impact duck & smooth gain state
        var masterLpL = 0.0f
        var masterLpR = 0.0f
        var slowMoMix = 0.0f
        var smoothGain = 0.0f
        var curImpactDuck = 1.0f

        var track: AudioTrack? = null
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        fun openTrack(): AudioTrack? {
            if (released) return null
            return try {
                val created = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(minBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (created.state != AudioTrack.STATE_INITIALIZED) {
                    try { created.release() } catch (_: Throwable) {}
                    null
                } else {
                    created.play()
                    created
                }
            } catch (_: Throwable) {
                null
            }
        }

        fun closeTrack() {
            val t = track ?: return
            track = null
            try {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.pause()
                }
            } catch (_: Throwable) {}
            try { t.stop() } catch (_: Throwable) {}
            try { t.release() } catch (_: Throwable) {}
        }

        try {
            pendingProfile?.let {
                deckA.load(it)
                pendingProfile = null
            }

            while (!released) {
                val shouldPlay = musicEnabled && !paused && hasAudioFocus
                if (!shouldPlay) {
                    closeTrack()
                    smoothGain = 0.0f
                    synchronized(lock) {
                        if (!released && (!musicEnabled || paused || !hasAudioFocus)) {
                            try {
                                lock.wait()
                            } catch (_: InterruptedException) {
                                // Check loop condition
                            }
                        }
                    }
                    continue
                }

                // Consume any pending track switch onto the inactive deck for seamless crossfade
                val next = pendingProfile
                if (next != null) {
                    pendingProfile = null
                    val targetDeck = if (activeIsA) deckB else deckA
                    targetDeck.load(next)
                    activeIsA = !activeIsA
                    crossfade = 0.0f
                }

                val audioTrack = track ?: openTrack().also { track = it } ?: break
                if (audioTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try {
                        audioTrack.play()
                    } catch (_: Throwable) {
                    }
                }

                val curIntensity = intensity
                val targetGain = musicVolume * duckFactor * 0.96f
                val targetSlowMo = if (slowMo) 1.0f else 0.0f
                val nitroOn = nitroActive
                val reqDuck = impactDuck
                if (reqDuck < curImpactDuck) {
                    curImpactDuck = reqDuck
                }
                impactDuck = 1.0f
                val activeDeck = if (activeIsA) deckA else deckB
                val oldDeck = if (activeIsA) deckB else deckA

                // Zero-allocation stereo inner sample loop
                for (i in 0 until chunkFrames) {
                    smoothGain += (targetGain - smoothGain) * 0.004f
                    slowMoMix += (targetSlowMo - slowMoMix) * 0.0018f
                    curImpactDuck += (1.0f - curImpactDuck) * 0.00055f

                    val outL: Float
                    val outR: Float
                    if (crossfade < 1.0f && oldDeck.loaded) {
                        crossfade += crossfadeStep
                        if (crossfade > 1.0f) crossfade = 1.0f
                        val invCf = 1.0f - crossfade
                        activeDeck.nextStereoSample(curIntensity, nitroOn)
                        val nL = activeDeck.outL
                        val nR = activeDeck.outR
                        oldDeck.nextStereoSample(curIntensity, nitroOn)
                        outL = nL * crossfade + oldDeck.outL * invCf
                        outR = nR * crossfade + oldDeck.outR * invCf
                    } else {
                        activeDeck.nextStereoSample(curIntensity, nitroOn)
                        outL = activeDeck.outL
                        outR = activeDeck.outR
                    }

                    // Slow-mo low-pass damping (~650 Hz cutoff when fully active)
                    val lpAlpha = 0.92f - slowMoMix * 0.76f
                    masterLpL += (outL - masterLpL) * lpAlpha
                    masterLpR += (outR - masterLpR) * lpAlpha
                    val totalGain = smoothGain * curImpactDuck
                    val mixL = (outL * (1.0f - slowMoMix) + masterLpL * slowMoMix) * totalGain
                    val mixR = (outR * (1.0f - slowMoMix) + masterLpR * slowMoMix) * totalGain

                    val outIdx = i * 2
                    pcmBuffer[outIdx] = (tanh((mixL * 1.24f).toDouble()) * 31000.0).toInt().coerceIn(-32767, 32767).toShort()
                    pcmBuffer[outIdx + 1] = (tanh((mixR * 1.24f).toDouble()) * 31000.0).toInt().coerceIn(-32767, 32767).toShort()
                }

                val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    closeTrack()
                    break
                }
            }
        } catch (_: Throwable) {
            // Avoid crashing the game process if an audioHAL throws during lifecycle teardown
        } finally {
            closeTrack()
            synchronized(lock) {
                if (workerThread === Thread.currentThread()) {
                    workerThread = null
                }
            }
        }
    }

    /**
     * Self-contained pre-allocated multi-stem synthesizer deck.
     * No objects are allocated inside [nextSample].
     */
    private class VoiceDeck(private val sr: Int) {
        private val twoPi = 2.0 * PI

        var loaded: Boolean = false
            private set

        // Zero-alloc stereo output registers
        var outL: Float = 0.0f
        var outR: Float = 0.0f

        private var profile: TrackMusicProfile = TrackMusicProfiles.garageProfile()
        private var genre: MusicGenre = profile.genre
        private var rootMidi: Int = profile.rootMidi
        private var scale: IntArray = profile.scaleSemitones
        private var bassPat: IntArray = profile.bassPattern
        private var leadPat: IntArray = profile.leadPattern
        private var kickPat: IntArray = profile.kickPattern
        private var snarePat: IntArray = profile.snarePattern
        private var hatPat: IntArray = profile.hatPattern

        // Sequencer clock
        private var stepIndex = 0
        private var stepSamples = 0.0
        private var stepLength = 3000.0
        private var beatPhase = 0.0
        private var barCounter = 0

        // Drum envelopes & oscillators
        private var kickEnv = 0.0f
        private var kickPhase = 0.0
        private var kickFreq = 150.0f
        private var sidechainEnv = 0.0f

        private var snareEnv = 0.0f
        private var snareToneEnv = 0.0f
        private var snarePhase = 0.0
        private var snareHpState = 0.0f

        private var hatEnv = 0.0f
        private var hatHpState = 0.0f
        private var hatPan = 0.0f
        private var riserEnv = 0.0f
        private var riserLp = 0.0f

        // Fast deterministic PRNG (xorshift32) for noise
        private var rng = 0x5A3C1E77

        // Bass synth
        private var bassPhase = 0.0
        private var bassSubPhase = 0.0
        private var bassEnv = 0.0f
        private var bassLp = 0.0f

        // Stereo detuned lead synth
        private var leadPhase = 0.0
        private var leadPhaseDetune = 0.0
        private var leadEnv = 0.0f
        private var leadLpL = 0.0f
        private var leadLpR = 0.0f

        // Pursuit arp layer
        private var arpPhase = 0.0
        private var arpEnv = 0.0f
        private var arpPan = 0.0f

        // Warm stereo triad pad bed
        private var padP1 = 0.0
        private var padP2 = 0.0
        private var padP3 = 0.0
        private var padInc1 = 164.8 / sr.toDouble()
        private var padInc2 = 196.0 / sr.toDouble()
        private var padInc3 = 246.9 / sr.toDouble()

        // Zero-alloc stereo ping-pong slap delay buffers (~135ms L / ~185ms R at 24 kHz)
        private val delaySizeL = 3240
        private val delaySizeR = 4440
        private val delayBufL = FloatArray(delaySizeL)
        private val delayBufR = FloatArray(delaySizeR)
        private var delayIdxL = 0
        private var delayIdxR = 0
        private var delayLpL = 0.0f
        private var delayLpR = 0.0f

        private val invSr = 1.0 / sr.toDouble()
        private val twoPiOverSr = twoPi * invSr
        private val invIntMax = 1.0f / Int.MAX_VALUE.toFloat()

        // Cached per-track / per-genre constants (updated in load())
        private var sr15OverBpm = (sr * 15.0) / 120.0
        private var evenSwing = 1.0
        private var oddSwing = 1.0
        private var reverbMixScaled = 0.0f
        private var bassCutBase = 0.08f
        private var leadCutBase = 0.09f
        private var kickEndFreq = 46.0f
        private var kickDecay = 0.9981f
        private var snarePhaseInc = twoPiOverSr * 192.0
        private var snareNoiseMix = 0.72f
        private var snareBodyMix = 0.42f
        private var snareDecay = 0.9970f
        private var bassDecay = 0.9990f
        private var leadDecay = 0.9991f

        // Cached per-step phase increments (updated in triggerStep())
        private var bassInc = 82.41 * invSr
        private var bassSubInc = 41.205 * invSr
        private var leadInc = 329.63 * invSr
        private var leadDetuneInc = 329.63 * 1.006 * invSr
        private var arpInc = 440.0 * invSr

        // Cached per-intensity parameters (updated only when intensity changes or track loads)
        private var cachedIntensity: MusicIntensity? = null
        private var cachedBaseStepSamples = 3000.0
        private var cachedPadLevel = 0.13f
        private var cachedKickGain = 0.24f
        private var cachedSnareGain = 0.12f
        private var cachedHatGain = 0.09f
        private var cachedBassGain = 0.34f
        private var cachedLeadGain = 0.16f
        private var cachedArpGain = 0.0f

        fun load(p: TrackMusicProfile) {
            profile = p
            genre = p.genre
            rootMidi = p.rootMidi
            scale = p.scaleSemitones
            bassPat = p.bassPattern
            leadPat = p.leadPattern
            kickPat = p.kickPattern
            snarePat = p.snarePattern
            hatPat = p.hatPattern
            stepIndex = 0
            stepSamples = 0.0
            barCounter = 0

            sr15OverBpm = (sr * 15.0) / p.bpm
            evenSwing = 1.0 + p.swing
            oddSwing = 1.0 - p.swing
            reverbMixScaled = p.reverbMix * 0.55f
            bassCutBase = 0.08f + p.brightness * 0.16f
            leadCutBase = 0.09f + p.brightness * 0.25f

            kickEndFreq = when (genre) {
                MusicGenre.INDUSTRIAL_FINALS -> 54.0f
                MusicGenre.MONSOON_PERCUSSION -> 50.0f
                else -> 46.0f
            }
            val isMonsoon = genre == MusicGenre.MONSOON_PERCUSSION
            kickDecay = if (isMonsoon) 0.9985f else 0.9981f
            snarePhaseInc = twoPiOverSr * (if (isMonsoon) 245.0 else 192.0)
            snareNoiseMix = if (isMonsoon) 0.42f else 0.72f
            snareBodyMix = if (isMonsoon) 0.85f else 0.42f
            snareDecay = if (isMonsoon) 0.9978f else 0.9970f
            bassDecay = when (genre) {
                MusicGenre.ALPINE_TRANCE -> 0.9988f
                MusicGenre.GARAGE_GROOVE -> 0.9993f
                else -> 0.9990f
            }
            leadDecay = if (genre == MusicGenre.GARAGE_GROOVE) 0.9994f else 0.9991f

            // Precompute warm triad chord phase increments one octave above bass root
            val thirdOffset = if (scale.size > 2) scale[2] else 3
            val fifthOffset = if (scale.size > 4) scale[4] else 7
            padInc1 = TrackMusicProfiles.midiToHz(rootMidi + 12) * invSr
            padInc2 = TrackMusicProfiles.midiToHz(rootMidi + 12 + thirdOffset) * invSr
            padInc3 = TrackMusicProfiles.midiToHz(rootMidi + 12 + fifthOffset) * invSr

            cachedIntensity = null
            loaded = true
            triggerStep(0, MusicIntensity.MENU)
        }

        private fun updateIntensityCache(intensity: MusicIntensity) {
            cachedIntensity = intensity
            val tempoMult = when (intensity) {
                MusicIntensity.MENU -> 0.96
                MusicIntensity.RACE -> 1.0
                MusicIntensity.PURSUIT -> 1.03
                MusicIntensity.FINAL_STRETCH -> if (profile.hasBossEdge) 1.08 else 1.06
            }
            cachedBaseStepSamples = sr15OverBpm / tempoMult
            cachedPadLevel = when (intensity) {
                MusicIntensity.MENU -> if (genre == MusicGenre.GARAGE_GROOVE) 0.16f else 0.13f
                MusicIntensity.RACE -> when (genre) {
                    MusicGenre.ALPINE_TRANCE, MusicGenre.OUTRUN_COAST -> 0.11f
                    MusicGenre.SYNTHWAVE_NIGHT -> 0.09f
                    else -> 0.055f
                }
                MusicIntensity.PURSUIT -> 0.05f
                MusicIntensity.FINAL_STRETCH -> 0.07f
            }
            cachedKickGain = when (intensity) {
                MusicIntensity.MENU -> 0.24f
                MusicIntensity.RACE -> 0.56f
                MusicIntensity.PURSUIT -> 0.62f
                MusicIntensity.FINAL_STRETCH -> 0.68f
            }
            cachedSnareGain = when (intensity) {
                MusicIntensity.MENU -> 0.12f
                MusicIntensity.RACE -> 0.34f
                MusicIntensity.PURSUIT -> 0.40f
                MusicIntensity.FINAL_STRETCH -> 0.46f
            }
            cachedHatGain = when (intensity) {
                MusicIntensity.MENU -> 0.09f
                MusicIntensity.RACE -> 0.16f
                MusicIntensity.PURSUIT -> 0.20f
                MusicIntensity.FINAL_STRETCH -> 0.23f
            }
            cachedBassGain = when (intensity) {
                MusicIntensity.MENU -> 0.34f
                MusicIntensity.RACE -> 0.40f
                MusicIntensity.PURSUIT -> 0.44f
                MusicIntensity.FINAL_STRETCH -> 0.46f
            }
            cachedLeadGain = when (intensity) {
                MusicIntensity.MENU -> 0.16f
                MusicIntensity.RACE -> 0.25f
                MusicIntensity.PURSUIT -> 0.30f
                MusicIntensity.FINAL_STRETCH -> 0.34f
            }
            cachedArpGain = when (intensity) {
                MusicIntensity.PURSUIT -> 0.14f
                MusicIntensity.FINAL_STRETCH -> 0.19f
                else -> 0.0f
            }
        }

        fun nextStereoSample(intensity: MusicIntensity, nitroOn: Boolean) {
            if (!loaded) {
                outL = 0.0f
                outR = 0.0f
                return
            }
            if (intensity != cachedIntensity) {
                updateIntensityCache(intensity)
            }

            if (stepSamples <= 0.0) {
                val swingFactor = if ((stepIndex and 1) == 0) evenSwing else oddSwing
                stepLength = (cachedBaseStepSamples * swingFactor).coerceAtLeast(1000.0)
                triggerStep(stepIndex, intensity)
                stepIndex = (stepIndex + 1) and 15
                if (stepIndex == 0) barCounter++
                stepSamples = stepLength
            }
            stepSamples -= 1.0
            beatPhase += invSr
            sidechainEnv *= 0.99915f
            val scDuck = 1.0f - sidechainEnv * 0.42f

            // --- 1. Kick (mono punch center) ---
            var kick = 0.0f
            if (kickEnv > 0.0005f) {
                kickPhase += kickFreq * twoPiOverSr
                if (kickPhase > twoPi) kickPhase -= twoPi
                kick = sin(kickPhase).toFloat() * kickEnv
                kickFreq += (kickEndFreq - kickFreq) * 0.011f
                kickEnv *= kickDecay
            }

            // --- 2. Snare / Tabla Accent ---
            var snare = 0.0f
            if (snareEnv > 0.0005f) {
                val n = nextNoise()
                snareHpState += (n - snareHpState) * 0.35f
                val hpNoise = n - snareHpState
                snarePhase += snarePhaseInc
                if (snarePhase > twoPi) snarePhase -= twoPi
                val body = sin(snarePhase).toFloat() * snareToneEnv
                snare = hpNoise * snareEnv * snareNoiseMix + body * snareBodyMix
                snareEnv *= snareDecay
                snareToneEnv *= 0.9984f
            }

            // --- 3. Stereo Alternating Hi-Hat ---
            var hat = 0.0f
            if (hatEnv > 0.0005f) {
                val n = nextNoise()
                hatHpState += (n - hatHpState) * 0.65f
                hat = (n - hatHpState) * hatEnv
                hatEnv *= 0.9935f
            }

            // --- Bar-4 Pursuit / Final Stretch Riser Sweep ---
            var riser = 0.0f
            if (riserEnv > 0.001f) {
                val n = nextNoise()
                val cut = (0.06f + (1.0f - riserEnv) * 0.52f).coerceIn(0.05f, 0.72f)
                riserLp += (n - riserLp) * cut
                riser = riserLp * riserEnv * 0.20f
                riserEnv *= 0.99965f
            }

            // --- 4. Bass Synth (tight mono + kick sidechain ducking!) ---
            var bass = 0.0f
            if (bassEnv > 0.001f) {
                bassPhase += bassInc
                if (bassPhase >= 1.0) bassPhase -= 1.0
                bassSubPhase += bassSubInc
                if (bassSubPhase >= 1.0) bassSubPhase -= 1.0

                val saw = (bassPhase * 2.0 - 1.0).toFloat()
                val sub = sin(bassSubPhase * twoPi).toFloat()
                val rawBass = when (genre) {
                    MusicGenre.DESERT_ROCK -> tanh((saw * 1.9f + sub * 0.6f).toDouble()).toFloat() * 0.85f
                    MusicGenre.INDUSTRIAL_FINALS -> tanh((saw * 2.4f + sub * 0.8f).toDouble()).toFloat() * 0.80f
                    MusicGenre.GARAGE_GROOVE -> sub * 0.75f + (1.0f - 4.0f * abs(bassPhase.toFloat() - 0.5f)) * 0.28f
                    MusicGenre.MONSOON_PERCUSSION -> sub * 0.68f + saw * 0.36f
                    else -> saw * 0.66f + sub * 0.42f
                }
                val cutoff = (bassCutBase + bassEnv * 0.24f + if (nitroOn) 0.12f else 0.0f).coerceIn(0.05f, 0.78f)
                bassLp += (rawBass - bassLp) * cutoff
                bass = bassLp * bassEnv * scDuck
                bassEnv *= bassDecay
            }

            // --- 5. Wide Stereo Detuned Lead Synth ---
            var leadL = 0.0f
            var leadR = 0.0f
            if (leadEnv > 0.0008f) {
                leadPhase += leadInc
                if (leadPhase >= 1.0) leadPhase -= 1.0
                leadPhaseDetune += leadDetuneInc
                if (leadPhaseDetune >= 1.0) leadPhaseDetune -= 1.0

                val saw1 = (leadPhase * 2.0 - 1.0).toFloat()
                val saw2 = (leadPhaseDetune * 2.0 - 1.0).toFloat()
                val tri = (1.0f - 4.0f * abs(leadPhase.toFloat() - 0.5f))
                val sq = if (leadPhase < 0.5) 0.7f else -0.7f

                val rawL: Float
                val rawR: Float
                when (genre) {
                    MusicGenre.SYNTHWAVE_NIGHT -> { rawL = saw1 * 0.80f; rawR = saw2 * 0.80f }
                    MusicGenre.OUTRUN_COAST -> { rawL = saw1 * 0.48f + tri * 0.42f; rawR = saw2 * 0.48f + tri * 0.42f }
                    MusicGenre.DESERT_ROCK -> {
                        val g = tanh(((saw1 + sq * 0.7f) * 1.8f).toDouble()).toFloat() * 0.62f
                        rawL = g; rawR = g * 0.92f + saw2 * 0.14f
                    }
                    MusicGenre.ALPINE_TRANCE -> { rawL = saw1 * 0.78f + saw2 * 0.22f; rawR = saw2 * 0.78f + saw1 * 0.22f }
                    MusicGenre.MONSOON_PERCUSSION -> { rawL = tri * 0.55f + saw1 * 0.35f; rawR = tri * 0.55f + saw2 * 0.35f }
                    MusicGenre.INDUSTRIAL_FINALS -> {
                        rawL = tanh(((saw1 + sq * 0.6f) * 1.6f).toDouble()).toFloat() * 0.64f
                        rawR = tanh(((saw2 + sq * 0.6f) * 1.6f).toDouble()).toFloat() * 0.64f
                    }
                    MusicGenre.GARAGE_GROOVE -> { rawL = tri * 0.70f; rawR = tri * 0.68f }
                }
                val lpCut = (leadCutBase + leadEnv * 0.28f + if (nitroOn) 0.14f else 0.0f).coerceIn(0.06f, 0.84f)
                leadLpL += (rawL - leadLpL) * lpCut
                leadLpR += (rawR - leadLpR) * lpCut
                leadL = leadLpL * leadEnv
                leadR = leadLpR * leadEnv
                leadEnv *= leadDecay
            }

            // --- 6. Stereo Bouncing Pursuit / Final Stretch Arpeggio ---
            var arp = 0.0f
            if (arpEnv > 0.0008f) {
                arpPhase += arpInc
                if (arpPhase >= 1.0) arpPhase -= 1.0
                arp = (arpPhase * 2.0 - 1.0).toFloat() * 0.5f * arpEnv
                arpEnv *= 0.9978f
            }

            // --- 7. Warm Stereo Pad / Chord Bed (sidechain pumped!) ---
            val lfo = 0.82f + 0.18f * sin(beatPhase * 0.75).toFloat()
            padP1 += padInc1
            if (padP1 >= 1.0) padP1 -= 1.0
            padP2 += padInc2
            if (padP2 >= 1.0) padP2 -= 1.0
            padP3 += padInc3
            if (padP3 >= 1.0) padP3 -= 1.0
            val p1 = sin(padP1 * twoPi).toFloat()
            val p2 = sin(padP2 * twoPi).toFloat() * 0.78f
            val p3 = sin(padP3 * twoPi).toFloat() * 0.78f
            val padGain = 0.36f * cachedPadLevel * lfo * scDuck
            val padL = (p1 + p2 * 0.92f + p3 * 0.45f) * padGain
            val padR = (p1 + p2 * 0.45f + p3 * 0.92f) * padGain

            val dryL = leadL * cachedLeadGain + arp * cachedArpGain * (1.0f - arpPan) + padL
            val dryR = leadR * cachedLeadGain + arp * cachedArpGain * (1.0f + arpPan) + padR

            // Stereo ping-pong slap delay on melodic stems only (keeps kick/bass razor tight!)
            val dL = delayBufL[delayIdxL]
            val dR = delayBufR[delayIdxR]
            delayLpL += (dL - delayLpL) * 0.42f
            delayLpR += (dR - delayLpR) * 0.42f
            delayBufL[delayIdxL] = dryL + delayLpR * 0.38f
            delayBufR[delayIdxR] = dryR + delayLpL * 0.38f
            if (++delayIdxL >= delaySizeL) delayIdxL = 0
            if (++delayIdxR >= delaySizeR) delayIdxR = 0

            val center = kick * cachedKickGain + snare * cachedSnareGain + bass * cachedBassGain
            val hatL = hat * cachedHatGain * (1.0f - hatPan)
            val hatR = hat * cachedHatGain * (1.0f + hatPan)
            outL = center + hatL + dryL + delayLpL * reverbMixScaled + riser * 0.85f
            outR = center + hatR + dryR + delayLpR * reverbMixScaled + riser * 1.15f
        }

        private fun triggerStep(step: Int, intensity: MusicIntensity) {
            val isDownbeat = (step and 3) == 0
            val barIdx = barCounter and 3
            val isFillBar = barIdx == 3 && (intensity == MusicIntensity.PURSUIT || intensity == MusicIntensity.FINAL_STRETCH)
            val chordShift = when (barIdx) {
                1 -> if (genre == MusicGenre.ALPINE_TRANCE || genre == MusicGenre.SYNTHWAVE_NIGHT) 5 else 0
                2 -> if (genre == MusicGenre.OUTRUN_COAST) 3 else 5
                3 -> if (genre == MusicGenre.DESERT_ROCK || genre == MusicGenre.MONSOON_PERCUSSION) 1 else 4
                else -> 0
            }

            // Kick + Sidechain trigger
            if (kickPat[step] > 0 && (intensity != MusicIntensity.MENU || isDownbeat)) {
                kickEnv = if (isDownbeat) 1.0f else 0.78f
                sidechainEnv = if (isDownbeat) 1.0f else 0.65f
                kickFreq = when (genre) {
                    MusicGenre.INDUSTRIAL_FINALS -> 185.0f
                    MusicGenre.MONSOON_PERCUSSION -> 132.0f
                    else -> 158.0f
                }
                kickPhase = 0.0
            }

            // Snare / Tabla + Bar-4 16th-note drum fill
            val fillSnare = isFillBar && step >= 12
            if ((snarePat[step] > 0 || fillSnare) && (intensity != MusicIntensity.MENU || step == 12)) {
                val vel = when {
                    fillSnare -> 0.55f + (step - 12) * 0.14f
                    step == 4 || step == 12 -> 1.0f
                    else -> 0.62f
                }
                snareEnv = vel
                snareToneEnv = vel * (if (genre == MusicGenre.MONSOON_PERCUSSION) 0.92f else 0.70f)
                snarePhase = 0.0
            }

            // Bar-4 riser sweep leading back into bar 1
            if (isFillBar && step == 10) {
                riserEnv = 0.92f
            }

            // Stereo alternating Hi-Hat
            if (hatPat[step] > 0) {
                val accent = if ((step and 3) == 2) 0.95f else if ((step and 1) == 1) 0.58f else 0.72f
                hatEnv = accent * (if (intensity == MusicIntensity.MENU) 0.65f else 1.0f)
                hatPan = if ((step and 1) == 0) -0.34f else 0.34f
            }

            // Bass
            val bDeg = bassPat[step]
            if (bDeg >= 0) {
                val midi = degreeToMidi(bDeg + chordShift, octaveOffset = 0)
                bassInc = TrackMusicProfiles.midiToHz(midi) * invSr
                bassSubInc = bassInc * 0.5
                bassEnv = if (isDownbeat) 0.95f else 0.78f
            }

            // Lead
            val lDeg = leadPat[step]
            if (lDeg >= 0) {
                val oct = if (rootMidi <= 41) 2 else 1
                val midi = degreeToMidi(lDeg + chordShift, octaveOffset = oct)
                leadInc = TrackMusicProfiles.midiToHz(midi) * invSr
                leadDetuneInc = leadInc * 1.007
                leadEnv = if (isDownbeat) 0.90f else 0.74f
            }

            // Pursuit / Final Stretch stereo bouncing 16th arp sparkle
            if (intensity == MusicIntensity.PURSUIT || intensity == MusicIntensity.FINAL_STRETCH) {
                val arpDeg = when (step and 3) {
                    0 -> 0
                    1 -> 2
                    2 -> 4
                    else -> if (profile.hasBossEdge) 7 else 6
                }
                val midi = degreeToMidi(arpDeg + chordShift, octaveOffset = 2)
                arpInc = TrackMusicProfiles.midiToHz(midi) * invSr
                arpEnv = 0.72f
                arpPan = when (step and 3) {
                    0 -> -0.50f
                    1 -> 0.45f
                    2 -> -0.25f
                    else -> 0.55f
                }
            }
        }

        private fun degreeToMidi(degree: Int, octaveOffset: Int): Int {
            val len = scale.size
            val d = if (degree >= 0) degree else 0
            val oct = d / len + octaveOffset
            val idx = d % len
            return (rootMidi + oct * 12 + scale[idx]).coerceIn(28, 96)
        }

        private fun nextNoise(): Float {
            var x = rng
            x = x xor (x shl 13)
            x = x xor (x ushr 17)
            x = x xor (x shl 5)
            rng = x
            return (x.toFloat() * invIntMax).coerceIn(-1.0f, 1.0f)
        }
    }
}
