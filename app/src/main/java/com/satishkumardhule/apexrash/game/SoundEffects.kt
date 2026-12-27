package com.satishkumardhule.apexrash.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffects(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private val engineSampleRate = 16000
    private val engineChunkSamples = 800 // 50ms crisp responsive pitch chunks
    private val maxConcurrentSfxVoices = 6
    private val cueCooldownMs = 35L
    private val maxCachedCues = 64
    private val engineIdleMaxTicks = 17 // ~1.5s at 90ms idle tick before releasing AudioTrack

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var engineEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var sfxVolume: Float = 0.85f

    @Volatile
    var engineVolume: Float = 0.80f

    @Volatile
    var hapticIntensity: Float = 0.85f

    // Shared AudioFocus state pushed by RashMusicEngine's single AudioFocusRequest
    @Volatile
    var audioFocusPaused: Boolean = false

    @Volatile
    var audioFocusDuckFactor: Float = 1.0f

    @Volatile
    private var released: Boolean = false

    // Cached Vibrator lookup (avoid per-call getSystemService overhead)
    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    // Cached AudioTrack configuration & min buffer sizes (avoid per-SFX builder/JNI overhead)
    private val sfxAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private val sfxAudioFormat: AudioFormat by lazy {
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }

    private val engineAudioFormat: AudioFormat by lazy {
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(engineSampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }

    private val sfxMinBufferBytes: Int by lazy {
        AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)
    }

    private val engineMinBufferBytes: Int by lazy {
        AudioTrack.getMinBufferSize(
            engineSampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(engineChunkSamples * 4)
    }

    // Cached unit-volume synthesized PCM buffers & per-cue burst cooldown gate
    private val pcmCacheLock = Any()
    private val pcmCache = HashMap<List<ToneStep>, ShortArray>(32)
    private val lastCueMs = HashMap<List<ToneStep>, Long>(32)
    private val activeSfxVoices = AtomicInteger(0)

    // Priority + end-time gate so subtle UI ticks never cancel crash/takedown slams
    @Volatile
    private var hapticLockUntilMs: Long = 0L
    @Volatile
    private var hapticLockPriority: Int = 0

    // Preview rate-limiting timestamps (elapsedRealtime ms)
    @Volatile
    private var lastSfxPreviewMs: Long = 0L
    @Volatile
    private var lastEnginePreviewMs: Long = 0L
    @Volatile
    private var lastHapticPreviewMs: Long = 0L

    // Real-time procedural motorcycle engine audio state
    @Volatile private var engineActive = false
    @Volatile private var engineRpm = 0.2f
    @Volatile private var engineNitro = false
    @Volatile private var engineTunnel = false
    @Volatile private var engineGear = 1
    @Volatile private var engineChopper = false
    private val engineLock = Any()
    private var engineJob: Job? = null
    private val uiPitchJitter = AtomicInteger(0)

    // --- UI & Feedback Audio ---

    fun playUpgrade() {
        playToneSequence(STEPS_UPGRADE)
        vibrate(32, priority = 1)
    }

    fun playErrorSoft() {
        playToneSequence(STEPS_ERROR_SOFT)
        vibrate(20, priority = 0)
    }

    fun playDetentTick() {
        val idx = (uiPitchJitter.getAndIncrement() and 0x7FFFFFFF) % STEPS_DETENT_JITTER.size
        playToneSequence(STEPS_DETENT_JITTER[idx])
        vibrate(8, priority = 0)
    }

    fun playHoldSwap() {
        playToneSequence(STEPS_HOLD_SWAP)
        vibrate(12, priority = 0)
    }

    // Rate-limited live slider preview cues
    fun playSfxPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSfxPreviewMs < 110L) return
        lastSfxPreviewMs = now
        playToneSequence(STEPS_SFX_PREVIEW)
    }

    fun playEnginePreview() {
        val now = SystemClock.elapsedRealtime()
        if (!engineEnabled || released || audioFocusPaused || now - lastEnginePreviewMs < 140L) return
        lastEnginePreviewMs = now
        val vol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        playRawSteps(steps = STEPS_ENGINE_PREVIEW, volumeScale = vol)
    }

    fun playHapticPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHapticPreviewMs < 120L) return
        lastHapticPreviewMs = now
        vibrate(22, priority = 1)
    }

    // --- Apex Rash Motorcycle Combat Audio ---

    fun playRashPunch() {
        playToneSequence(STEPS_RASH_PUNCH)
        vibrate(26, priority = 2)
    }

    fun playRashChainClang() {
        playToneSequence(STEPS_RASH_CHAIN_CLANG)
        vibrate(32, priority = 2)
    }

    fun playRashPipeSmash() {
        playToneSequence(STEPS_RASH_PIPE_SMASH)
        vibrate(46, priority = 2)
    }

    fun playRashKick() {
        playToneSequence(STEPS_RASH_KICK)
        vibrate(30, priority = 2)
    }

    fun playRashNitro() {
        playToneSequence(STEPS_RASH_NITRO)
        vibrate(36, priority = 1)
    }

    fun playRashTakedown() {
        playToneSequence(STEPS_RASH_TAKEDOWN)
        vibrate(62, priority = 3)
    }

    fun playRashNearMiss() {
        playToneSequence(STEPS_RASH_NEAR_MISS)
        vibrate(14, priority = 1)
    }

    fun playRashCrash() {
        playToneSequence(STEPS_RASH_CRASH)
        vibrate(85, priority = 3)
    }

    fun playRashSiren() {
        playToneSequence(STEPS_RASH_SIREN)
        vibrate(16, priority = 1)
    }

    fun playRashFinish() {
        playToneSequence(STEPS_RASH_FINISH)
        vibrate(70, priority = 3)
    }

    fun playCountdownBeep(isGo: Boolean) {
        if (isGo) {
            playToneSequence(STEPS_COUNTDOWN_GO)
            vibrate(45, priority = 2)
        } else {
            playToneSequence(STEPS_COUNTDOWN_TICK)
            vibrate(18, priority = 1)
        }
    }

    fun playUpshiftPop() {
        playToneSequence(STEPS_UPSHIFT_POP)
        vibrate(10, priority = 0)
    }

    fun playHornAlert() {
        playToneSequence(STEPS_HORN_ALERT)
        vibrate(16, priority = 1)
    }

    fun playSlipstreamPass() {
        playToneSequence(STEPS_SLIPSTREAM_PASS)
        vibrate(12, priority = 0)
    }

    fun playWaterSplash() {
        playToneSequence(STEPS_WATER_SPLASH)
        vibrate(14, priority = 1)
    }

    fun playAirLaunch() {
        playToneSequence(STEPS_AIR_LAUNCH)
        vibrate(24, priority = 1)
    }

    fun playTireScreech() {
        playToneSequence(STEPS_TIRE_SCREECH)
        vibrate(18, priority = 1)
    }

    fun playRadarFlash() {
        playToneSequence(STEPS_RADAR_FLASH)
        vibrate(15, priority = 1)
    }

    fun playThunderRumble() {
        playToneSequence(STEPS_THUNDER_RUMBLE)
    }

    fun playPoliceRadioBeep(isEvaded: Boolean = false) {
        if (isEvaded) {
            playToneSequence(STEPS_POLICE_EVADED)
            vibrate(22, priority = 1)
        } else {
            playToneSequence(STEPS_POLICE_ALERT)
            vibrate(18, priority = 1)
        }
    }

    fun playNitroPickup() {
        playToneSequence(STEPS_NITRO_PICKUP)
        vibrate(20, priority = 1)
    }

    fun playGunshot(isHit: Boolean) {
        playToneSequence(if (isHit) STEPS_GUNSHOT_HIT else STEPS_GUNSHOT)
        vibrate(if (isHit) 52 else 18, priority = if (isHit) 3 else 1)
    }

    fun playCoincidenceRoll() {
        playToneSequence(STEPS_COINCIDENCE_ROLL)
        vibrate(14, priority = 1)
    }

    fun updateEngine(
        active: Boolean,
        rpm: Float,
        gear: Int,
        nitro: Boolean,
        inTunnel: Boolean,
        chopper: Boolean = false
    ) {
        val shouldRun = active && engineEnabled && !audioFocusPaused && !released
        engineActive = shouldRun
        engineRpm = rpm.coerceIn(0.15f, 1.05f)
        engineGear = gear.coerceIn(1, 6)
        engineNitro = nitro
        engineTunnel = inTunnel
        engineChopper = chopper && !inTunnel
        if (shouldRun) {
            synchronized(engineLock) {
                if (!released && engineActive && (engineJob == null || engineJob?.isActive != true)) {
                    startEngineLoopLocked()
                }
            }
        }
    }

    fun release() {
        released = true
        engineActive = false
        synchronized(engineLock) {
            engineJob?.cancel()
            engineJob = null
        }
        scope.cancel()
        synchronized(pcmCacheLock) {
            pcmCache.clear()
            lastCueMs.clear()
        }
    }

    private fun startEngineLoopLocked() {
        engineJob?.cancel()
        val job = scope.launch {
            var track: AudioTrack? = null
            try {
                val sr = engineSampleRate
                val chunkSamples = engineChunkSamples
                val twoPiOverSr = (2.0 * PI) / sr
                val rotorInc = twoPiOverSr * 10.5
                track = AudioTrack.Builder()
                    .setAudioAttributes(sfxAudioAttributes)
                    .setAudioFormat(engineAudioFormat)
                    .setBufferSizeInBytes(engineMinBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                var playing = true
                var idleTicks = 0

                val buf = ShortArray(chunkSamples)
                var phase1 = 0.0
                var phase2 = 0.0
                var rotorPhase = 0.0
                var curFreq = 72.0
                while (!released) {
                    val effVol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
                    if (!engineActive || !engineEnabled || audioFocusPaused || effVol <= 0.01f) {
                        if (playing) {
                            runCatching {
                                track.pause()
                                track.flush()
                            }
                            playing = false
                        }
                        if (++idleTicks >= engineIdleMaxTicks) break
                        delay(90L)
                        continue
                    }
                    idleTicks = 0
                    if (!playing) {
                        runCatching { track.play() }
                        playing = true
                    }
                    val targetFreq = (58.0 + engineRpm * 145.0 + (engineGear - 1) * 16.0) *
                        (if (engineNitro) 1.24 else 1.0)
                    val tunnelOn = engineTunnel
                    val chopperOn = engineChopper
                    val amp = (0.085 + engineRpm * 0.045 + (if (engineNitro) 0.035 else 0.0)) *
                        (if (tunnelOn) 1.25 else 1.0) * effVol
                    for (i in 0 until chunkSamples) {
                        curFreq += (targetFreq - curFreq) * 0.004
                        val p1Inc = twoPiOverSr * curFreq
                        phase1 += p1Inc
                        phase2 += p1Inc * 2.01
                        var w = 0.62 * sin(phase1) + 0.28 * sin(phase2) + 0.14 * sin(phase1 * 3.0)
                        if (tunnelOn) w += 0.16 * sin(phase1 - 0.85)
                        var sample = w * amp
                        if (chopperOn) {
                            rotorPhase += rotorInc
                            val gate = (0.5 + 0.5 * sin(rotorPhase)).let { it * it * it }
                            sample += sin(rotorPhase * 4.2) * gate * 0.055 * effVol
                        }
                        buf[i] = (sample * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    if (phase1 > 1e6) phase1 %= (2.0 * PI)
                    if (phase2 > 1e6) phase2 %= (2.0 * PI)
                    if (rotorPhase > 1e6) rotorPhase %= (2.0 * PI)
                    if (track.write(buf, 0, chunkSamples) < 0) break
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
        engineJob = job
        job.invokeOnCompletion {
            synchronized(engineLock) {
                if (engineJob === job) {
                    engineJob = null
                }
            }
        }
    }

    private fun vibrate(ms: Long, priority: Int = 0) {
        val intensity = hapticIntensity.coerceIn(0f, 1f)
        if (!hapticsEnabled || intensity <= 0.05f || released) return
        val now = SystemClock.elapsedRealtime()
        if (now < hapticLockUntilMs && priority < hapticLockPriority) return
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            val scaledMs = (ms * (0.55f + intensity * 0.45f)).toLong().coerceAtLeast(6L)
            hapticLockUntilMs = now + scaledMs
            hapticLockPriority = priority
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (vib.hasAmplitudeControl()) {
                    val scaledAmp = (intensity * 255f).toInt().coerceIn(1, 255)
                    vib.vibrate(VibrationEffect.createOneShot(scaledMs, scaledAmp))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val effectId = when {
                        priority >= 3 -> VibrationEffect.EFFECT_HEAVY_CLICK
                        priority >= 1 -> VibrationEffect.EFFECT_CLICK
                        else -> VibrationEffect.EFFECT_TICK
                    }
                    vib.vibrate(VibrationEffect.createPredefined(effectId))
                } else {
                    vib.vibrate(VibrationEffect.createOneShot(scaledMs, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(scaledMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun tryAcquireSfxVoice(): Boolean {
        while (true) {
            val cur = activeSfxVoices.get()
            if (cur >= maxConcurrentSfxVoices) return false
            if (activeSfxVoices.compareAndSet(cur, cur + 1)) return true
        }
    }

    private fun getOrSynthesizePcm(steps: List<ToneStep>): ShortArray? {
        synchronized(pcmCacheLock) {
            pcmCache[steps]?.let { return it }
        }
        val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
        if (totalSamples <= 0) return null
        val pcm = ShortArray(totalSamples)
        val invSr = 1.0 / sampleRate
        val twoPiOverSr = (2.0 * PI) * invSr
        val fourPiOverSr = (4.0 * PI) * invSr
        val maxScale = Short.MAX_VALUE * 0.72
        var cursor = 0
        for (step in steps) {
            val count = (sampleRate * step.durationMs) / 1000
            val denom = count.coerceAtLeast(1).toDouble()
            val omega1 = twoPiOverSr * step.frequencyHz
            val omega2 = fourPiOverSr * step.frequencyHz
            val decayStep = -step.decay / denom
            val ampScale = step.amplitude * maxScale
            for (i in 0 until count) {
                val env = exp(decayStep * i)
                val wave = sin(omega1 * i) + 0.25 * sin(omega2 * i)
                val sample = (wave * ampScale * env)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                if (cursor + i < pcm.size) {
                    pcm[cursor + i] = sample.toShort()
                }
            }
            cursor += count
        }
        synchronized(pcmCacheLock) {
            if (!released && pcmCache.size < maxCachedCues) {
                pcmCache[steps] = pcm
            }
        }
        return pcm
    }

    private fun playToneSequence(steps: List<ToneStep>) {
        if (!soundEnabled || released || audioFocusPaused || steps.isEmpty()) return
        val vol = sfxVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        playRawSteps(steps, vol)
    }

    private fun playRawSteps(steps: List<ToneStep>, volumeScale: Float) {
        if (released || steps.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        synchronized(pcmCacheLock) {
            val prev = lastCueMs[steps]
            if (prev != null && now - prev < cueCooldownMs) return
            if (prev != null || lastCueMs.size < maxCachedCues) {
                lastCueMs[steps] = now
            }
        }
        if (!tryAcquireSfxVoice()) return
        val gain = volumeScale.coerceIn(0f, 1f)
        val job = try {
            scope.launch {
                var track: AudioTrack? = null
                try {
                    if (released) return@launch
                    val pcm = getOrSynthesizePcm(steps) ?: return@launch
                    if (released) return@launch
                    track = AudioTrack.Builder()
                        .setAudioAttributes(sfxAudioAttributes)
                        .setAudioFormat(sfxAudioFormat)
                        .setBufferSizeInBytes(maxOf(sfxMinBufferBytes, pcm.size * 2))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    val written = track.write(pcm, 0, pcm.size)
                    if (written > 0 && !released) {
                        track.setVolume(gain)
                        track.play()
                        val playMs = (pcm.size * 1000L) / sampleRate + 60L
                        delay(playMs)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                } finally {
                    runCatching { track?.stop() }
                    runCatching { track?.release() }
                }
            }
        } catch (_: Throwable) {
            activeSfxVoices.decrementAndGet()
            return
        }
        job.invokeOnCompletion { activeSfxVoices.decrementAndGet() }
    }

    private data class ToneStep(
        val frequencyHz: Double,
        val durationMs: Int,
        val amplitude: Double,
        val decay: Double
    )

    private companion object {
        val STEPS_UPGRADE = listOf(
            ToneStep(523.25, 65, 0.22, 7.0),
            ToneStep(659.25, 65, 0.24, 7.0),
            ToneStep(783.99, 80, 0.25, 6.0),
            ToneStep(1046.5, 170, 0.28, 5.0)
        )
        val STEPS_ERROR_SOFT = listOf(
            ToneStep(280.0, 65, 0.18, 9.0),
            ToneStep(220.0, 90, 0.16, 9.0)
        )
        val STEPS_DETENT_JITTER: Array<List<ToneStep>> = Array(5) { idx ->
            listOf(ToneStep(1180.0 * (0.94 + (idx * 0.03)), 18, 0.14, 14.0))
        }
        val STEPS_HOLD_SWAP = listOf(
            ToneStep(460.0, 32, 0.16, 10.0),
            ToneStep(690.0, 42, 0.18, 9.0)
        )
        val STEPS_SFX_PREVIEW = listOf(ToneStep(880.0, 32, 0.20, 10.0))
        val STEPS_ENGINE_PREVIEW = listOf(
            ToneStep(130.0, 55, 0.24, 5.5),
            ToneStep(195.0, 65, 0.22, 6.0)
        )
        val STEPS_RASH_PUNCH = listOf(
            ToneStep(175.0, 48, 0.30, 10.5),
            ToneStep(95.0, 62, 0.28, 8.5)
        )
        val STEPS_RASH_CHAIN_CLANG = listOf(
            ToneStep(1480.0, 28, 0.24, 12.0),
            ToneStep(980.0, 42, 0.22, 10.0),
            ToneStep(2100.0, 58, 0.18, 9.0)
        )
        val STEPS_RASH_PIPE_SMASH = listOf(
            ToneStep(620.0, 32, 0.26, 9.5),
            ToneStep(140.0, 88, 0.34, 6.5)
        )
        val STEPS_RASH_KICK = listOf(
            ToneStep(140.0, 56, 0.32, 9.0),
            ToneStep(78.0, 72, 0.28, 7.5)
        )
        val STEPS_RASH_NITRO = listOf(
            ToneStep(120.0, 65, 0.24, 4.0),
            ToneStep(210.0, 75, 0.26, 3.8),
            ToneStep(360.0, 105, 0.28, 3.5),
            ToneStep(520.0, 130, 0.24, 4.2)
        )
        val STEPS_RASH_TAKEDOWN = listOf(
            ToneStep(150.0, 65, 0.34, 6.0),
            ToneStep(392.0, 65, 0.26, 5.5),
            ToneStep(587.33, 80, 0.28, 5.0),
            ToneStep(880.0, 175, 0.30, 3.8)
        )
        val STEPS_RASH_NEAR_MISS = listOf(
            ToneStep(540.0, 38, 0.16, 8.0),
            ToneStep(310.0, 56, 0.14, 9.0)
        )
        val STEPS_RASH_CRASH = listOf(
            ToneStep(115.0, 95, 0.36, 5.2),
            ToneStep(74.0, 140, 0.34, 4.4),
            ToneStep(240.0, 60, 0.20, 8.5)
        )
        val STEPS_RASH_SIREN = listOf(
            ToneStep(698.46, 110, 0.15, 3.0),
            ToneStep(932.33, 110, 0.15, 3.0)
        )
        val STEPS_RASH_FINISH = listOf(
            ToneStep(392.0, 75, 0.26, 4.5),
            ToneStep(523.25, 75, 0.26, 4.5),
            ToneStep(659.25, 90, 0.28, 4.2),
            ToneStep(783.99, 110, 0.28, 4.0),
            ToneStep(1046.5, 260, 0.32, 2.8)
        )
        val STEPS_COUNTDOWN_GO = listOf(
            ToneStep(880.0, 110, 0.28, 3.2),
            ToneStep(1174.66, 220, 0.30, 2.8)
        )
        val STEPS_COUNTDOWN_TICK = listOf(ToneStep(523.25, 110, 0.24, 5.0))
        val STEPS_UPSHIFT_POP = listOf(
            ToneStep(160.0, 24, 0.22, 12.0),
            ToneStep(95.0, 32, 0.16, 10.0)
        )
        val STEPS_HORN_ALERT = listOf(
            ToneStep(370.0, 95, 0.18, 2.2),
            ToneStep(466.16, 95, 0.16, 2.2)
        )
        val STEPS_SLIPSTREAM_PASS = listOf(
            ToneStep(420.0, 45, 0.14, 7.0),
            ToneStep(760.0, 75, 0.16, 6.0)
        )
        val STEPS_WATER_SPLASH = listOf(
            ToneStep(320.0, 55, 0.14, 4.5),
            ToneStep(190.0, 95, 0.16, 4.0)
        )
        val STEPS_AIR_LAUNCH = listOf(
            ToneStep(260.0, 55, 0.18, 4.0),
            ToneStep(520.0, 85, 0.22, 3.8),
            ToneStep(780.0, 120, 0.20, 3.5)
        )
        val STEPS_TIRE_SCREECH = listOf(
            ToneStep(1180.0, 48, 0.11, 5.5),
            ToneStep(960.0, 64, 0.10, 5.5)
        )
        val STEPS_RADAR_FLASH = listOf(
            ToneStep(1560.0, 32, 0.18, 9.0),
            ToneStep(2093.0, 64, 0.16, 6.5)
        )
        val STEPS_THUNDER_RUMBLE = listOf(
            ToneStep(82.0, 180, 0.24, 2.2),
            ToneStep(58.0, 260, 0.22, 1.8)
        )
        val STEPS_POLICE_EVADED = listOf(
            ToneStep(659.25, 55, 0.16, 8.0),
            ToneStep(880.0, 65, 0.18, 7.0),
            ToneStep(1318.5, 110, 0.20, 5.5)
        )
        val STEPS_POLICE_ALERT = listOf(
            ToneStep(1720.0, 28, 0.16, 10.0),
            ToneStep(1480.0, 28, 0.14, 10.0),
            ToneStep(1860.0, 42, 0.18, 8.0)
        )
        val STEPS_NITRO_PICKUP = listOf(
            ToneStep(523.25, 36, 0.22, 8.0),
            ToneStep(783.99, 44, 0.24, 7.0),
            ToneStep(1046.5, 68, 0.26, 6.0),
            ToneStep(1568.0, 90, 0.20, 5.5)
        )
        val STEPS_GUNSHOT = listOf(
            ToneStep(1850.0, 14, 0.34, 18.0),
            ToneStep(340.0, 28, 0.32, 14.0),
            ToneStep(110.0, 55, 0.24, 9.0)
        )
        val STEPS_GUNSHOT_HIT = listOf(
            ToneStep(2100.0, 16, 0.38, 18.0),
            ToneStep(260.0, 38, 0.38, 12.0),
            ToneStep(85.0, 88, 0.36, 7.5)
        )
        val STEPS_COINCIDENCE_ROLL = listOf(
            ToneStep(440.0, 32, 0.16, 9.0),
            ToneStep(659.25, 32, 0.18, 9.0),
            ToneStep(987.77, 48, 0.20, 7.0)
        )
    }
}
