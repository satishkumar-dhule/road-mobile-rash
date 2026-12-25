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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffects(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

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
    private var engineJob: Job? = null
    private var uiPitchJitter = 0

    // --- UI & Feedback Audio ---

    fun playUpgrade() {
        playToneSequence(
            listOf(
                ToneStep(523.25, 65, 0.22, 7.0),
                ToneStep(659.25, 65, 0.24, 7.0),
                ToneStep(783.99, 80, 0.25, 6.0),
                ToneStep(1046.5, 170, 0.28, 5.0)
            )
        )
        vibrate(32, priority = 1)
    }

    fun playErrorSoft() {
        playToneSequence(
            listOf(
                ToneStep(280.0, 65, 0.18, 9.0),
                ToneStep(220.0, 90, 0.16, 9.0)
            )
        )
        vibrate(20, priority = 0)
    }

    fun playDetentTick() {
        val jitter = 0.94 + ((uiPitchJitter++ % 5) * 0.03)
        playToneSequence(listOf(ToneStep(1180.0 * jitter, 18, 0.14, 14.0)))
        vibrate(8, priority = 0)
    }

    fun playHoldSwap() {
        playToneSequence(
            listOf(
                ToneStep(460.0, 32, 0.16, 10.0),
                ToneStep(690.0, 42, 0.18, 9.0)
            )
        )
        vibrate(12, priority = 0)
    }

    // Rate-limited live slider preview cues
    fun playSfxPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSfxPreviewMs < 110L) return
        lastSfxPreviewMs = now
        playToneSequence(listOf(ToneStep(880.0, 32, 0.20, 10.0)))
    }

    fun playEnginePreview() {
        val now = SystemClock.elapsedRealtime()
        if (!engineEnabled || released || audioFocusPaused || now - lastEnginePreviewMs < 140L) return
        lastEnginePreviewMs = now
        val vol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        playRawSteps(
            steps = listOf(
                ToneStep(130.0, 55, 0.24, 5.5),
                ToneStep(195.0, 65, 0.22, 6.0)
            ),
            volumeScale = vol
        )
    }

    fun playHapticPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHapticPreviewMs < 120L) return
        lastHapticPreviewMs = now
        vibrate(22, priority = 1)
    }

    // --- Apex Rash Motorcycle Combat Audio ---

    fun playRashPunch() {
        playToneSequence(
            listOf(
                ToneStep(175.0, 48, 0.30, 10.5),
                ToneStep(95.0, 62, 0.28, 8.5)
            )
        )
        vibrate(26, priority = 2)
    }

    fun playRashChainClang() {
        playToneSequence(
            listOf(
                ToneStep(1480.0, 28, 0.24, 12.0),
                ToneStep(980.0, 42, 0.22, 10.0),
                ToneStep(2100.0, 58, 0.18, 9.0)
            )
        )
        vibrate(32, priority = 2)
    }

    fun playRashPipeSmash() {
        playToneSequence(
            listOf(
                ToneStep(620.0, 32, 0.26, 9.5),
                ToneStep(140.0, 88, 0.34, 6.5)
            )
        )
        vibrate(46, priority = 2)
    }

    fun playRashKick() {
        playToneSequence(
            listOf(
                ToneStep(140.0, 56, 0.32, 9.0),
                ToneStep(78.0, 72, 0.28, 7.5)
            )
        )
        vibrate(30, priority = 2)
    }

    fun playRashNitro() {
        playToneSequence(
            listOf(
                ToneStep(120.0, 65, 0.24, 4.0),
                ToneStep(210.0, 75, 0.26, 3.8),
                ToneStep(360.0, 105, 0.28, 3.5),
                ToneStep(520.0, 130, 0.24, 4.2)
            )
        )
        vibrate(36, priority = 1)
    }

    fun playRashTakedown() {
        playToneSequence(
            listOf(
                ToneStep(150.0, 65, 0.34, 6.0),
                ToneStep(392.0, 65, 0.26, 5.5),
                ToneStep(587.33, 80, 0.28, 5.0),
                ToneStep(880.0, 175, 0.30, 3.8)
            )
        )
        vibrate(62, priority = 3)
    }

    fun playRashNearMiss() {
        playToneSequence(
            listOf(
                ToneStep(540.0, 38, 0.16, 8.0),
                ToneStep(310.0, 56, 0.14, 9.0)
            )
        )
        vibrate(14, priority = 1)
    }

    fun playRashCrash() {
        playToneSequence(
            listOf(
                ToneStep(115.0, 95, 0.36, 5.2),
                ToneStep(74.0, 140, 0.34, 4.4),
                ToneStep(240.0, 60, 0.20, 8.5)
            )
        )
        vibrate(85, priority = 3)
    }

    fun playRashSiren() {
        playToneSequence(
            listOf(
                ToneStep(698.46, 110, 0.15, 3.0),
                ToneStep(932.33, 110, 0.15, 3.0)
            )
        )
        vibrate(16, priority = 1)
    }

    fun playRashFinish() {
        playToneSequence(
            listOf(
                ToneStep(392.0, 75, 0.26, 4.5),
                ToneStep(523.25, 75, 0.26, 4.5),
                ToneStep(659.25, 90, 0.28, 4.2),
                ToneStep(783.99, 110, 0.28, 4.0),
                ToneStep(1046.5, 260, 0.32, 2.8)
            )
        )
        vibrate(70, priority = 3)
    }

    fun playCountdownBeep(isGo: Boolean) {
        if (isGo) {
            playToneSequence(
                listOf(
                    ToneStep(880.0, 110, 0.28, 3.2),
                    ToneStep(1174.66, 220, 0.30, 2.8)
                )
            )
            vibrate(45, priority = 2)
        } else {
            playToneSequence(listOf(ToneStep(523.25, 110, 0.24, 5.0)))
            vibrate(18, priority = 1)
        }
    }

    fun playUpshiftPop() {
        playToneSequence(
            listOf(
                ToneStep(160.0, 24, 0.22, 12.0),
                ToneStep(95.0, 32, 0.16, 10.0)
            )
        )
        vibrate(10, priority = 0)
    }

    fun playHornAlert() {
        playToneSequence(
            listOf(
                ToneStep(370.0, 95, 0.18, 2.2),
                ToneStep(466.16, 95, 0.16, 2.2)
            )
        )
        vibrate(16, priority = 1)
    }

    fun playSlipstreamPass() {
        playToneSequence(
            listOf(
                ToneStep(420.0, 45, 0.14, 7.0),
                ToneStep(760.0, 75, 0.16, 6.0)
            )
        )
        vibrate(12, priority = 0)
    }

    fun playWaterSplash() {
        playToneSequence(
            listOf(
                ToneStep(320.0, 55, 0.14, 4.5),
                ToneStep(190.0, 95, 0.16, 4.0)
            )
        )
        vibrate(14, priority = 1)
    }

    fun playAirLaunch() {
        playToneSequence(
            listOf(
                ToneStep(260.0, 55, 0.18, 4.0),
                ToneStep(520.0, 85, 0.22, 3.8),
                ToneStep(780.0, 120, 0.20, 3.5)
            )
        )
        vibrate(24, priority = 1)
    }

    fun playTireScreech() {
        playToneSequence(
            listOf(
                ToneStep(1180.0, 48, 0.11, 5.5),
                ToneStep(960.0, 64, 0.10, 5.5)
            )
        )
        vibrate(18, priority = 1)
    }

    fun playRadarFlash() {
        playToneSequence(
            listOf(
                ToneStep(1560.0, 32, 0.18, 9.0),
                ToneStep(2093.0, 64, 0.16, 6.5)
            )
        )
        vibrate(15, priority = 1)
    }

    fun playThunderRumble() {
        playToneSequence(
            listOf(
                ToneStep(82.0, 180, 0.24, 2.2),
                ToneStep(58.0, 260, 0.22, 1.8)
            )
        )
    }

    fun playPoliceRadioBeep(isEvaded: Boolean = false) {
        if (isEvaded) {
            playToneSequence(
                listOf(
                    ToneStep(659.25, 55, 0.16, 8.0),
                    ToneStep(880.0, 65, 0.18, 7.0),
                    ToneStep(1318.5, 110, 0.20, 5.5)
                )
            )
            vibrate(22, priority = 1)
        } else {
            playToneSequence(
                listOf(
                    ToneStep(1720.0, 28, 0.16, 10.0),
                    ToneStep(1480.0, 28, 0.14, 10.0),
                    ToneStep(1860.0, 42, 0.18, 8.0)
                )
            )
            vibrate(18, priority = 1)
        }
    }

    fun updateEngine(
        active: Boolean,
        rpm: Float,
        gear: Int,
        nitro: Boolean,
        inTunnel: Boolean,
        chopper: Boolean = false
    ) {
        engineActive = active && engineEnabled && !audioFocusPaused && !released
        engineRpm = rpm.coerceIn(0.15f, 1.05f)
        engineGear = gear.coerceIn(1, 6)
        engineNitro = nitro
        engineTunnel = inTunnel
        engineChopper = chopper && !inTunnel
        if (engineActive && (engineJob == null || engineJob?.isActive != true)) {
            startEngineLoop()
        }
    }

    fun release() {
        released = true
        engineActive = false
        engineJob?.cancel()
        engineJob = null
        scope.cancel()
    }

    private fun startEngineLoop() {
        engineJob?.cancel()
        engineJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val sr = 16000
                val chunkSamples = 800 // 50ms crisp responsive pitch chunks
                val minBuf = AudioTrack.getMinBufferSize(
                    sr,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, chunkSamples * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()

                val buf = ShortArray(chunkSamples)
                var phase1 = 0.0
                var phase2 = 0.0
                var rotorPhase = 0.0
                var curFreq = 72.0
                while (!released) {
                    val effVol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
                    if (!engineActive || !engineEnabled || audioFocusPaused || effVol <= 0.01f) {
                        delay(90L)
                        continue
                    }
                    val targetFreq = (58.0 + engineRpm * 145.0 + (engineGear - 1) * 16.0) *
                        (if (engineNitro) 1.24 else 1.0)
                    val amp = (0.085 + engineRpm * 0.045 + (if (engineNitro) 0.035 else 0.0)) *
                        (if (engineTunnel) 1.25 else 1.0) * effVol
                    val chopperOn = engineChopper
                    for (i in 0 until chunkSamples) {
                        curFreq += (targetFreq - curFreq) * 0.004
                        phase1 += 2.0 * PI * curFreq / sr
                        phase2 += 2.0 * PI * (curFreq * 2.01) / sr
                        var w = 0.62 * sin(phase1) + 0.28 * sin(phase2) + 0.14 * sin(phase1 * 3.0)
                        if (engineTunnel) w += 0.16 * sin(phase1 - 0.85)
                        var sample = w * amp
                        if (chopperOn) {
                            rotorPhase += 2.0 * PI * 10.5 / sr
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
                    track.write(buf, 0, chunkSamples)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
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

    private data class ToneStep(
        val frequencyHz: Double,
        val durationMs: Int,
        val amplitude: Double,
        val decay: Double
    )

    private fun playToneSequence(steps: List<ToneStep>) {
        if (!soundEnabled || released || audioFocusPaused || steps.isEmpty()) return
        val vol = sfxVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        playRawSteps(steps, vol)
    }

    private fun playRawSteps(steps: List<ToneStep>, volumeScale: Float) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0 || released) return@launch
                val pcm = ShortArray(totalSamples)
                var cursor = 0
                for (step in steps) {
                    val count = (sampleRate * step.durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / sampleRate
                        val env = exp(-step.decay * i.toDouble() / count.coerceAtLeast(1))
                        val wave = sin(2.0 * PI * step.frequencyHz * t) +
                            0.25 * sin(4.0 * PI * step.frequencyHz * t)
                        val sample = (wave * step.amplitude * env * Short.MAX_VALUE * 0.72 * volumeScale)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        if (cursor + i < pcm.size) {
                            pcm[cursor + i] = sample.toShort()
                        }
                    }
                    cursor += count
                }
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val playMs = (totalSamples * 1000L) / sampleRate + 60L
                delay(playMs)
            } catch (_: Exception) {
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }
}
