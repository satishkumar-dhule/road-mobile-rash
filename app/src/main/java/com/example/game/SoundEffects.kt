package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffects(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var sfxVolume: Float = 0.85f

    @Volatile
    var hapticIntensity: Float = 0.85f

    // Real-time procedural motorcycle engine audio state
    @Volatile private var engineActive = false
    @Volatile private var engineRpm = 0.2f
    @Volatile private var engineNitro = false
    @Volatile private var engineTunnel = false
    @Volatile private var engineGear = 1
    @Volatile private var engineChopper = false
    @Volatile private var engineDestroyed = false
    private var engineJob: kotlinx.coroutines.Job? = null
    private var uiPitchJitter = 0

    fun playDiceTick() {
        playToneSequence(listOf(ToneStep(520.0, 28, 0.20, 9.0)))
        vibrate(12)
    }

    fun playHop(step: Int) {
        val freq = 340.0 + (step % 8) * 32.0
        playToneSequence(listOf(ToneStep(freq, 42, 0.16, 12.0)))
        vibrate(10)
    }

    fun playCoin() {
        playToneSequence(
            listOf(
                ToneStep(987.77, 55, 0.22, 8.0),
                ToneStep(1318.51, 120, 0.24, 6.0)
            )
        )
        vibrate(18)
    }

    fun playUpgrade() {
        playToneSequence(
            listOf(
                ToneStep(523.25, 65, 0.22, 7.0),
                ToneStep(659.25, 65, 0.24, 7.0),
                ToneStep(783.99, 80, 0.25, 6.0),
                ToneStep(1046.5, 170, 0.28, 5.0)
            )
        )
        vibrate(32)
    }

    fun playVaultTap(isBig: Boolean) {
        if (isBig) {
            playToneSequence(
                listOf(
                    ToneStep(880.0, 60, 0.24, 6.0),
                    ToneStep(1174.66, 130, 0.28, 5.0)
                )
            )
            vibrate(25)
        } else {
            playToneSequence(listOf(ToneStep(440.0, 50, 0.18, 9.0)))
            vibrate(15)
        }
    }

    fun playJackpot() {
        playToneSequence(
            listOf(
                ToneStep(523.25, 70, 0.24, 5.0),
                ToneStep(659.25, 70, 0.24, 5.0),
                ToneStep(783.99, 70, 0.25, 5.0),
                ToneStep(1046.5, 90, 0.28, 4.0),
                ToneStep(1318.5, 220, 0.30, 3.2)
            )
        )
        vibrate(55)
    }

    fun playFeverStart() {
        playToneSequence(
            listOf(
                ToneStep(440.0, 60, 0.22, 5.0),
                ToneStep(554.37, 60, 0.24, 5.0),
                ToneStep(659.25, 60, 0.26, 5.0),
                ToneStep(880.0, 110, 0.29, 4.0),
                ToneStep(1108.73, 180, 0.30, 3.0)
            )
        )
        vibrate(65)
    }

    fun playHit() {
        playToneSequence(
            listOf(
                ToneStep(210.0, 90, 0.28, 8.0),
                ToneStep(140.0, 120, 0.26, 7.0)
            )
        )
        vibrate(45)
    }

    fun playShieldBlock() {
        playToneSequence(
            listOf(
                ToneStep(740.0, 60, 0.22, 9.0),
                ToneStep(1108.73, 100, 0.18, 8.0)
            )
        )
        vibrate(28)
    }

    fun playWheelTick(pitchFactor: Float = 1f) {
        playToneSequence(listOf(ToneStep(680.0 * pitchFactor, 22, 0.22, 11.0)))
        vibrate(9)
    }

    fun playSlowMoTick(step: Int) {
        val freq = 360.0 + step * 58.0
        playToneSequence(listOf(ToneStep(freq, 46, 0.23, 8.0)))
        vibrate(16)
    }

    fun playNearMiss() {
        playToneSequence(
            listOf(
                ToneStep(520.0, 55, 0.18, 7.0),
                ToneStep(390.0, 75, 0.16, 8.0)
            )
        )
        vibrate(22)
    }

    fun playStreakUp(streak: Int) {
        val base = 440.0 + streak * 70.0
        playToneSequence(
            listOf(
                ToneStep(base, 55, 0.21, 7.0),
                ToneStep(base * 1.25, 105, 0.25, 5.5)
            )
        )
        vibrate(24)
    }

    fun playErrorSoft() {
        playToneSequence(
            listOf(
                ToneStep(280.0, 65, 0.18, 9.0),
                ToneStep(220.0, 90, 0.16, 9.0)
            )
        )
        vibrate(20)
    }

    fun playDetentTick() {
        val jitter = 0.94 + ((uiPitchJitter++ % 5) * 0.03)
        playToneSequence(listOf(ToneStep(1180.0 * jitter, 18, 0.14, 14.0)))
        vibrate(8)
    }

    fun playLockSnap(hasPreviewClear: Boolean = false) {
        if (hasPreviewClear) {
            playToneSequence(
                listOf(
                    ToneStep(320.0, 36, 0.22, 10.0),
                    ToneStep(640.0, 48, 0.20, 8.0)
                )
            )
            vibrate(22)
        } else {
            playToneSequence(listOf(ToneStep(240.0, 34, 0.22, 11.0)))
            vibrate(14)
        }
    }

    fun playRingClear(combo: Int, ringCount: Int) {
        val shift = 1.0 + (combo.coerceIn(0, 8) * 0.08)
        val steps = mutableListOf(
            ToneStep(523.25 * shift, 70, 0.24, 5.5),
            ToneStep(659.25 * shift, 75, 0.25, 5.0),
            ToneStep(783.99 * shift, 85, 0.26, 4.5)
        )
        if (ringCount >= 2 || combo >= 2) {
            steps.add(ToneStep(1046.50 * shift, 140, 0.29, 3.6))
        }
        if (ringCount >= 3 || combo >= 4) {
            steps.add(ToneStep(1318.51 * shift, 190, 0.30, 3.0))
        }
        playToneSequence(steps)
        vibrate(if (ringCount >= 2) 55 else 35)
    }

    fun playSpokeClear(combo: Int) {
        val shift = 1.0 + (combo.coerceIn(0, 8) * 0.08)
        playToneSequence(
            listOf(
                ToneStep(880.0 * shift, 55, 0.22, 6.0),
                ToneStep(1174.66 * shift, 75, 0.25, 5.0),
                ToneStep(1567.98 * shift, 160, 0.28, 3.8)
            )
        )
        vibrate(42)
    }

    fun playHoldSwap() {
        playToneSequence(
            listOf(
                ToneStep(460.0, 32, 0.16, 10.0),
                ToneStep(690.0, 42, 0.18, 9.0)
            )
        )
        vibrate(12)
    }

    fun playGameOver() {
        playToneSequence(
            listOf(
                ToneStep(392.0, 120, 0.22, 5.5),
                ToneStep(329.63, 130, 0.22, 5.5),
                ToneStep(261.63, 240, 0.24, 4.0)
            )
        )
        vibrate(70)
    }

    fun playPegChime(chainIndex: Int, isGoal: Boolean) {
        // Major pentatonic ascending scale (C5 D5 E5 G5 A5 C6 D6 E6 G6 A6)
        val scale = doubleArrayOf(
            523.25, 587.33, 659.25, 783.99, 880.0,
            1046.50, 1174.66, 1318.51, 1567.98, 1760.0
        )
        val idx = chainIndex.coerceIn(0, scale.lastIndex)
        val freq = scale[idx]
        if (isGoal) {
            playToneSequence(
                listOf(
                    ToneStep(freq, 65, 0.22, 6.5),
                    ToneStep(freq * 1.25, 95, 0.20, 6.0)
                )
            )
            vibrate(14)
        } else {
            playToneSequence(listOf(ToneStep(freq, 52, 0.17, 8.5)))
            vibrate(8)
        }
    }

    fun playBumperThump() {
        playToneSequence(
            listOf(
                ToneStep(165.0, 55, 0.26, 9.0),
                ToneStep(493.88, 60, 0.18, 8.0)
            )
        )
        vibrate(20)
    }

    fun playMultiBallSplit() {
        playToneSequence(
            listOf(
                ToneStep(659.25, 50, 0.22, 6.5),
                ToneStep(987.77, 65, 0.24, 6.0),
                ToneStep(1318.51, 120, 0.26, 4.5)
            )
        )
        vibrate(28)
    }

    fun playBucketCatch() {
        playToneSequence(
            listOf(
                ToneStep(523.25, 60, 0.24, 6.0),
                ToneStep(783.99, 80, 0.25, 5.0),
                ToneStep(1046.50, 140, 0.28, 4.0)
            )
        )
        vibrate(30)
    }

    fun playArmorCrack() {
        playToneSequence(
            listOf(
                ToneStep(920.0, 26, 0.22, 12.0),
                ToneStep(420.0, 46, 0.20, 9.0)
            )
        )
        vibrate(18)
    }

    fun playPortalWhoosh() {
        playToneSequence(
            listOf(
                ToneStep(320.0, 45, 0.18, 6.0),
                ToneStep(620.0, 55, 0.22, 5.5),
                ToneStep(1180.0, 90, 0.24, 5.0)
            )
        )
        vibrate(24)
    }

    fun playMeteorActivate() {
        playToneSequence(
            listOf(
                ToneStep(190.0, 65, 0.26, 6.0),
                ToneStep(290.0, 75, 0.25, 5.5),
                ToneStep(580.0, 110, 0.28, 4.5)
            )
        )
        vibrate(38)
    }

    fun playDeflectorClang() {
        playToneSequence(
            listOf(
                ToneStep(1240.0, 28, 0.16, 11.0),
                ToneStep(840.0, 40, 0.14, 10.0)
            )
        )
        vibrate(10)
    }

    // --- Apex Rash Motorcycle Combat Audio ---

    fun playRashPunch() {
        playToneSequence(
            listOf(
                ToneStep(175.0, 48, 0.30, 10.5),
                ToneStep(95.0, 62, 0.28, 8.5)
            )
        )
        vibrate(26)
    }

    fun playRashChainClang() {
        playToneSequence(
            listOf(
                ToneStep(1480.0, 28, 0.24, 12.0),
                ToneStep(980.0, 42, 0.22, 10.0),
                ToneStep(2100.0, 58, 0.18, 9.0)
            )
        )
        vibrate(32)
    }

    fun playRashPipeSmash() {
        playToneSequence(
            listOf(
                ToneStep(620.0, 32, 0.26, 9.5),
                ToneStep(140.0, 88, 0.34, 6.5)
            )
        )
        vibrate(46)
    }

    fun playRashKick() {
        playToneSequence(
            listOf(
                ToneStep(140.0, 56, 0.32, 9.0),
                ToneStep(78.0, 72, 0.28, 7.5)
            )
        )
        vibrate(30)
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
        vibrate(36)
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
        vibrate(62)
    }

    fun playRashNearMiss() {
        playToneSequence(
            listOf(
                ToneStep(540.0, 38, 0.16, 8.0),
                ToneStep(310.0, 56, 0.14, 9.0)
            )
        )
        vibrate(14)
    }

    fun playRashCrash() {
        playToneSequence(
            listOf(
                ToneStep(115.0, 95, 0.36, 5.2),
                ToneStep(74.0, 140, 0.34, 4.4),
                ToneStep(240.0, 60, 0.20, 8.5)
            )
        )
        vibrate(85)
    }

    fun playRashSiren() {
        playToneSequence(
            listOf(
                ToneStep(698.46, 110, 0.15, 3.0),
                ToneStep(932.33, 110, 0.15, 3.0)
            )
        )
        vibrate(16)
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
        vibrate(70)
    }

    fun playCountdownBeep(isGo: Boolean) {
        if (isGo) {
            playToneSequence(
                listOf(
                    ToneStep(880.0, 110, 0.28, 3.2),
                    ToneStep(1174.66, 220, 0.30, 2.8)
                )
            )
            vibrate(45)
        } else {
            playToneSequence(listOf(ToneStep(523.25, 110, 0.24, 5.0)))
            vibrate(18)
        }
    }

    fun playUpshiftPop() {
        playToneSequence(
            listOf(
                ToneStep(160.0, 24, 0.22, 12.0),
                ToneStep(95.0, 32, 0.16, 10.0)
            )
        )
        vibrate(10)
    }

    fun playHornAlert() {
        playToneSequence(
            listOf(
                ToneStep(370.0, 95, 0.18, 2.2),
                ToneStep(466.16, 95, 0.16, 2.2)
            )
        )
        vibrate(16)
    }

    fun playSlipstreamPass() {
        playToneSequence(
            listOf(
                ToneStep(420.0, 45, 0.14, 7.0),
                ToneStep(760.0, 75, 0.16, 6.0)
            )
        )
        vibrate(12)
    }

    fun playWaterSplash() {
        playToneSequence(
            listOf(
                ToneStep(320.0, 55, 0.14, 4.5),
                ToneStep(190.0, 95, 0.16, 4.0)
            )
        )
        vibrate(14)
    }

    fun playAirLaunch() {
        playToneSequence(
            listOf(
                ToneStep(260.0, 55, 0.18, 4.0),
                ToneStep(520.0, 85, 0.22, 3.8),
                ToneStep(780.0, 120, 0.20, 3.5)
            )
        )
        vibrate(24)
    }

    fun playTireScreech() {
        playToneSequence(
            listOf(
                ToneStep(1180.0, 48, 0.11, 5.5),
                ToneStep(960.0, 64, 0.10, 5.5)
            )
        )
        vibrate(18)
    }

    fun playRadarFlash() {
        playToneSequence(
            listOf(
                ToneStep(1560.0, 32, 0.18, 9.0),
                ToneStep(2093.0, 64, 0.16, 6.5)
            )
        )
        vibrate(15)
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
            vibrate(22)
        } else {
            // Classic Motorola-style police dispatch double squelch chirp
            playToneSequence(
                listOf(
                    ToneStep(1720.0, 28, 0.16, 10.0),
                    ToneStep(1480.0, 28, 0.14, 10.0),
                    ToneStep(1860.0, 42, 0.18, 8.0)
                )
            )
            vibrate(18)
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
        engineActive = active && soundEnabled && !engineDestroyed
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
        engineDestroyed = true
        engineActive = false
        engineJob?.cancel()
        engineJob = null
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
                while (!engineDestroyed) {
                    if (!engineActive || !soundEnabled) {
                        kotlinx.coroutines.delay(90L)
                        continue
                    }
                    val targetFreq = (58.0 + engineRpm * 145.0 + (engineGear - 1) * 16.0) *
                        (if (engineNitro) 1.24 else 1.0)
                    val amp = (0.085 + engineRpm * 0.045 + (if (engineNitro) 0.035 else 0.0)) *
                        (if (engineTunnel) 1.25 else 1.0) * sfxVolume.coerceIn(0f, 1f)
                    val chopperOn = engineChopper
                    for (i in 0 until chunkSamples) {
                        curFreq += (targetFreq - curFreq) * 0.004
                        phase1 += 2.0 * PI * curFreq / sr
                        phase2 += 2.0 * PI * (curFreq * 2.01) / sr
                        // Throaty sportbike exhaust harmonics with light tunnel resonance
                        var w = 0.62 * sin(phase1) + 0.28 * sin(phase2) + 0.14 * sin(phase1 * 3.0)
                        if (engineTunnel) w += 0.16 * sin(phase1 - 0.85)
                        var sample = w * amp
                        // Subtle overhead helicopter rotor "whup-whup" during 2-3 star pursuit
                        if (chopperOn) {
                            rotorPhase += 2.0 * PI * 10.5 / sr
                            val gate = (0.5 + 0.5 * sin(rotorPhase)).let { it * it * it }
                            sample += sin(rotorPhase * 4.2) * gate * 0.055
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
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun vibrate(ms: Long) {
        val intensity = hapticIntensity.coerceIn(0f, 1f)
        if (!hapticsEnabled || intensity <= 0.05f) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val scaledAmp = (intensity * 255f).toInt().coerceIn(1, 255)
                val scaledMs = (ms * (0.55f + intensity * 0.45f)).toLong().coerceAtLeast(6L)
                vibrator.vibrate(VibrationEffect.createOneShot(scaledMs, scaledAmp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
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
        if (!soundEnabled || steps.isEmpty()) return
        scope.launch {
            try {
                val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@launch
                val pcm = ShortArray(totalSamples)
                var cursor = 0
                for (step in steps) {
                    val count = (sampleRate * step.durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / sampleRate
                        val env = exp(-step.decay * i.toDouble() / count.coerceAtLeast(1))
                        val wave = sin(2.0 * PI * step.frequencyHz * t) +
                            0.25 * sin(4.0 * PI * step.frequencyHz * t)
                        val sample = (wave * step.amplitude * env * Short.MAX_VALUE * 0.72 * sfxVolume.coerceIn(0f, 1f))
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
                val track = AudioTrack.Builder()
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
                Thread.sleep(playMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }
}
